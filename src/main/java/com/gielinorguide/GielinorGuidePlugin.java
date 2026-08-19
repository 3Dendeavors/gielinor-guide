package com.gielinorguide;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.util.List;
import java.util.Locale;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import okhttp3.OkHttpClient;

@PluginDescriptor(
    name = "Gielinor Guide",
    description = "A conversational, Wiki-grounded OSRS guide in the RuneLite side panel",
    tags = {"guide", "wiki", "assistant", "help", "map"}
)
public final class GielinorGuidePlugin extends Plugin
{
    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private ClientToolbar clientToolbar;

    @Inject
    private WorldMapPointManager worldMapPointManager;

    @Inject
    private OkHttpClient httpClient;

    @Inject
    private Gson gson;

    @Inject
    private EventBus eventBus;

    @Inject
    private PluginManager pluginManager;

    @Inject
    private GielinorGuideConfig config;

    @Inject
    private ConfigManager configManager;

    private final ConversationState conversation = new ConversationState();
    private final LocationResolver locationResolver = new LocationResolver();
    private final TravelResolver travelResolver = new TravelResolver();
    private final QuestRequirementResolver questRequirementResolver =
        new QuestRequirementResolver(locationResolver);
    private final LocalTravelAdvisor localTravelAdvisor = new LocalTravelAdvisor(locationResolver);
    private final LocalMapIntentResolver localMapIntentResolver =
        new LocalMapIntentResolver(locationResolver);
    private final TravelIntentResolver travelIntentResolver = new TravelIntentResolver();
    private final BarracudaTrialsAdvisor barracudaTrialsAdvisor =
        new BarracudaTrialsAdvisor(locationResolver);
    private final SlayerTaskIntentResolver slayerTaskIntentResolver =
        new SlayerTaskIntentResolver();
    private final Map<String, VerifiedLocation> sessionDestinations = new LinkedHashMap<>();
    private GuideService guideService;
    private WikiDestinationClient wikiDestinationClient;
    private PlayerContextProvider playerContextProvider;
    private MapMarkerController mapMarkerController;
    private GuidePanel panel;
    private NavigationButton navigationButton;
    private volatile boolean running;
    private volatile VerifiedLocation lastTravelDestination;
    private int automaticRouteGeneration;

    @Provides
    GielinorGuideConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(GielinorGuideConfig.class);
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (playerContextProvider != null)
        {
            playerContextProvider.updateLocalSnapshot(
                event.getContainerId(), event.getItemContainer());
            if (event.getContainerId() == InventoryID.BANK &&
                (config.shareAllContext() || config.shareBank()) && panel != null)
            {
                SwingUtilities.invokeLater(() ->
                {
                    panel.setBankContextStatus(true, playerContextProvider.hasBankSnapshot());
                    panel.setStatus("Bank snapshot ready for guide and travel advice.");
                });
            }
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (playerContextProvider != null)
        {
            playerContextProvider.updateMagicLevel(client.getRealSkillLevel(Skill.MAGIC));
            playerContextProvider.updateLocation(client.getLocalPlayer() == null
                ? null : client.getLocalPlayer().getWorldLocation());
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (playerContextProvider != null && GielinorGuideConfig.GROUP.equals(event.getGroup()) &&
            ("shareAllContext".equals(event.getKey()) || "shareBank".equals(event.getKey())) &&
            !config.shareAllContext() && !config.shareBank())
        {
            playerContextProvider.clearBankSnapshot();
        }
        if (GielinorGuideConfig.GROUP.equals(event.getGroup()))
        {
            refreshIntegrationStatus();
        }
    }

    @Subscribe
    public void onPluginChanged(PluginChanged event)
    {
        if ("Shortest Path".equalsIgnoreCase(event.getPlugin().getName()))
        {
            refreshIntegrationStatus();
        }
    }

    @Override
    protected void startUp()
    {
        running = true;
        if ("gpt-5-mini".equals(config.openAiModel()))
        {
            // Migrate only the plugin's former default model. The API key and all
            // other settings are left untouched and are never displayed or logged.
            configManager.setConfiguration(GielinorGuideConfig.GROUP,
                "openAiModel", "gpt-5.6-terra");
        }
        WikiClient wikiClient = new WikiClient(httpClient, gson);
        OpenAiClient openAiClient = new OpenAiClient(httpClient, gson);
        guideService = new GuideService(
            wikiClient, openAiClient, conversation, locationResolver, travelResolver);
        wikiDestinationClient = new WikiDestinationClient(httpClient, gson);
        playerContextProvider = new PlayerContextProvider(client, clientThread, config);
        mapMarkerController = new MapMarkerController(
            client, clientThread, worldMapPointManager, eventBus);

        SwingUtilities.invokeLater(() ->
        {
            panel = new GuidePanel(this::submitQuestion, this::clearConversation, this::routeFromPanel);
            panel.setIntegrationStatus(integrationStatus());
            panel.setBankContextStatus(playerContextProvider.isBankSharingEnabled(),
                playerContextProvider.hasBankSnapshot());
            navigationButton = NavigationButton.builder()
                .tooltip("Gielinor Guide")
                .icon(GuideIcons.navigationIcon())
                .priority(6)
                .panel(panel)
                .build();
            clientToolbar.addNavigation(navigationButton);
        });
    }

    @Override
    protected void shutDown()
    {
        running = false;
        if (guideService != null)
        {
            guideService.clearContext();
        }
        if (wikiDestinationClient != null)
        {
            wikiDestinationClient.cancel();
        }
        if (mapMarkerController != null)
        {
            mapMarkerController.clear();
        }
        conversation.clear();
        lastTravelDestination = null;
        sessionDestinations.clear();
        SwingUtilities.invokeLater(() ->
        {
            if (navigationButton != null)
            {
                clientToolbar.removeNavigation(navigationButton);
            }
            panel = null;
            navigationButton = null;
        });
    }

    private void submitQuestion(String question)
    {
        panel.addUserMessage(question);
        Optional<VerifiedLocation> mapDestination = localMapIntentResolver.resolve(question);
        if (mapDestination.isPresent())
        {
            VerifiedLocation destination = mapDestination.get();
            conversation.addUserMessage(question);
            mapMarkerController.show(destination);
            GuideResponse response = new GuideResponse(
                "Marker added for " + destination.getName() + ". Open RuneLite's world map to view it.",
                Collections.singletonList(new WikiSource(destination.getName(),
                    destination.getSourceUrl(), destination.getGuidance())),
                Collections.emptyList());
            handleSuccess(response);
            return;
        }
        List<GuideMessage> questHistory = conversation.snapshot();
        if (questRequirementResolver.supports(question, questHistory))
        {
            conversation.addUserMessage(question);
            panel.setLoading(true);
            panel.setStatus("Checking your skills locally...");
            playerContextProvider.captureSkillLevels(levels ->
                questRequirementResolver.answer(question, levels, questHistory).ifPresent(response ->
                    SwingUtilities.invokeLater(() -> handleSuccess(response))));
            return;
        }
        if (slayerTaskIntentResolver.supports(question, questHistory))
        {
            conversation.addUserMessage(question);
            panel.setLoading(true);
            panel.setStatus("Reading your active Slayer assignment locally...");
            clientThread.invokeLater(() ->
            {
                SlayerTaskSnapshot task = SlayerTaskSnapshot.from(client);
                SwingUtilities.invokeLater(() -> handleSlayerQuestion(question, task));
            });
            return;
        }
        List<GuideMessage> history = conversation.snapshot();
        if (localTravelAdvisor.supports(question, history))
        {
            conversation.addUserMessage(question);
            panel.setLoading(true);
            panel.setStatus("Checking your inventory and bank locally...");
            playerContextProvider.captureTravelContext(context ->
            {
                GuideResponse response = localTravelAdvisor.answer(question, history, context);
                SwingUtilities.invokeLater(() ->
                {
                    handleSuccess(response);
                    if (!response.getDestinations().isEmpty())
                    {
                        VerifiedLocation destination = response.getDestinations().get(0);
                        if (response.getRouting() == GuideResponse.Routing.ROUTE_NOW)
                        {
                            IntegrationStatus integrations = integrationStatus();
                            if (integrations.isShortestPathReady())
                            {
                                scheduleAutomaticRoute(destination);
                            }
                            else
                            {
                                mapMarkerController.show(destination);
                                panel.setStatus(shortestPathFallbackMessage(integrations));
                            }
                        }
                        else if (response.getRouting() == GuideResponse.Routing.AFTER_PREPARATION)
                        {
                            IntegrationStatus integrations = integrationStatus();
                            if (integrations.isShortestPathReady())
                            {
                                scheduleAutomaticRoute(destination);
                            }
                            else
                            {
                                mapMarkerController.show(destination);
                                panel.setStatus(shortestPathFallbackMessage(integrations));
                            }
                        }
                    }
                });
            });
            return;
        }
        Optional<String> generalTravelDestination = travelIntentResolver.extractDestination(question);
        if (!generalTravelDestination.isPresent() && lastTravelDestination != null &&
            travelIntentResolver.isTravelFollowUp(question))
        {
            conversation.addUserMessage(question);
            askVerifiedTravelQuestion(question, lastTravelDestination);
            return;
        }
        if (generalTravelDestination.isPresent())
        {
            conversation.addUserMessage(question);
            String destinationQuery = generalTravelDestination.get();
            if (barracudaTrialsAdvisor.supports(destinationQuery))
            {
                panel.setLoading(true);
                panel.setStatus("Checking your Sailing level locally...");
                playerContextProvider.captureSkillLevels(levels -> SwingUtilities.invokeLater(() ->
                    handleSuccess(barracudaTrialsAdvisor.answer(levels))));
                return;
            }
            List<VerifiedLocation> localMatches = locationResolver.resolveMentions(destinationQuery);
            VerifiedLocation sessionMatch = sessionDestinations.get(normalizeDestination(destinationQuery));
            if (localMatches.isEmpty() && sessionMatch != null)
            {
                askVerifiedTravelQuestion(question, sessionMatch);
                return;
            }
            if (!localMatches.isEmpty())
            {
                askVerifiedTravelQuestion(question, localMatches.get(0));
                return;
            }
            if (!config.enableExternalRequests())
            {
                panel.addError("I do not have that destination in the local verified catalog. Enable external requests so I can check the OSRS Wiki for a verified map point.");
                return;
            }
            panel.setLoading(true);
            panel.setStatus("Finding a verified OSRS Wiki map point...");
            wikiDestinationClient.resolve(destinationQuery,
                location -> SwingUtilities.invokeLater(() ->
                    askVerifiedTravelQuestion(question, location)),
                () -> SwingUtilities.invokeLater(() ->
                {
                    if (running && panel != null)
                    {
                        panel.setStatus("No trusted map point found; answering without a marker...");
                        askOpenAi(question, false);
                    }
                }));
            return;
        }
        askOpenAi(question, true);
    }

    private void askOpenAi(String question, boolean addUserToConversation)
    {
        askOpenAi(question, addUserToConversation, Collections.emptyList(), null);
    }

    private void askVerifiedTravelQuestion(String question, VerifiedLocation destination)
    {
        lastTravelDestination = destination;
        sessionDestinations.put(normalizeDestination(destination.getName()), destination);
        for (String alias : destination.getAliases())
        {
            sessionDestinations.put(normalizeDestination(alias), destination);
        }
        panel.setStatus("Checking your items and the Wiki's travel guidance...");
        askOpenAi(question, false, Collections.singletonList(destination), destination);
    }

    private void askOpenAi(String question, boolean addUserToConversation,
        List<VerifiedLocation> verifiedDestinations, VerifiedLocation autoRouteDestination)
    {
        askOpenAi(question, addUserToConversation, verifiedDestinations,
            autoRouteDestination, "", null);
    }

    private void askOpenAi(String question, boolean addUserToConversation,
        List<VerifiedLocation> verifiedDestinations, VerifiedLocation autoRouteDestination,
        String additionalPlayerContext, String wikiQueryOverride)
    {
        if (!config.enableExternalRequests())
        {
            panel.setLoading(false);
            panel.addError("External requests are disabled. Enable them in Gielinor Guide settings after reviewing the data-sharing warning.");
            return;
        }

        String apiKey = config.openAiApiKey() == null ? "" : config.openAiApiKey().trim();
        if (apiKey.isEmpty())
        {
            panel.setLoading(false);
            panel.addError("Add an OpenAI API key in Gielinor Guide settings. API usage is billed separately from a ChatGPT subscription.");
            return;
        }
        if (!apiKey.toLowerCase(Locale.ENGLISH).startsWith("sk-"))
        {
            panel.setLoading(false);
            panel.addError("That does not look like an OpenAI API key. Check the key in Gielinor Guide settings and try again.");
            return;
        }
        String model = config.openAiModel() == null ? "" : config.openAiModel().trim();
        if (model.isEmpty())
        {
            panel.setLoading(false);
            panel.addError("Choose an OpenAI model in Gielinor Guide settings.");
            return;
        }

        if (addUserToConversation)
        {
            conversation.addUserMessage(question);
        }
        panel.setLoading(true);
        playerContextProvider.capture(playerContext ->
        {
            String combinedPlayerContext = additionalPlayerContext == null ||
                additionalPlayerContext.isEmpty() ? playerContext :
                playerContext + "\n" + additionalPlayerContext;
            SwingUtilities.invokeLater(() ->
            {
                if (panel != null)
                {
                    panel.setBankContextStatus(playerContextProvider.isBankSharingEnabled(),
                        playerContextProvider.hasBankSnapshot());
                }
            });
            guideService.ask(
                question, combinedPlayerContext, apiKey, model, verifiedDestinations,
                wikiQueryOverride,
                response -> SwingUtilities.invokeLater(() ->
                    handleOpenAiSuccess(response, autoRouteDestination)),
                error -> SwingUtilities.invokeLater(() -> handleError(error)));
        });
    }

    private void handleSlayerQuestion(String question, SlayerTaskSnapshot task)
    {
        if (!running || panel == null)
        {
            return;
        }
        if (!task.isActive())
        {
            handleSuccess(new GuideResponse(
                "RuneLite's current game state does not contain an active Slayer assignment. " +
                    "Get a task from a Slayer master, then try again; checking an enchanted gem should not normally be necessary.",
                Collections.emptyList(),
                Collections.emptyList()));
            return;
        }
        if (!config.shareAllContext() && !config.shareSlayerTask())
        {
            panel.addError("I found your Slayer assignment locally, but sharing it is disabled. Enable Share Slayer assignment—or Share all player context—in Gielinor Guide settings, then try again.");
            panel.setLoading(false);
            return;
        }
        panel.setStatus("Checking the OSRS Wiki task guide and your enabled gear context...");
        askOpenAi(question, false, Collections.emptyList(), null,
            task.asPlayerContext(), task.getWikiPageTitle());
    }

    private void handleOpenAiSuccess(GuideResponse response,
        VerifiedLocation autoRouteDestination)
    {
        if (autoRouteDestination == null)
        {
            handleSuccess(response);
            return;
        }

        GuideResponse routedResponse = new GuideResponse(
            response.getAnswer(), response.getSources(), response.getDestinations(),
            GuideResponse.Routing.ROUTE_NOW);
        handleSuccess(routedResponse);
        applyAutomaticRoute(autoRouteDestination);
    }

    private void applyAutomaticRoute(VerifiedLocation destination)
    {
        IntegrationStatus integrations = integrationStatus();
        if (integrations.isShortestPathReady())
        {
            scheduleAutomaticRoute(destination);
        }
        else
        {
            mapMarkerController.show(destination);
            panel.setStatus(shortestPathFallbackMessage(integrations));
        }
    }

    private void scheduleAutomaticRoute(VerifiedLocation destination)
    {
        int generation = ++automaticRouteGeneration;
        panel.setStatus("Applying Shortest Path route for " + destination.getName() + "...");
        javax.swing.Timer timer = new javax.swing.Timer(350, event ->
        {
            if (running && panel != null && generation == automaticRouteGeneration)
            {
                routeFromPanel(destination);
                panel.setStatus("Shortest Path route applied automatically for " +
                    destination.getName() + ".");
            }
        });
        timer.setRepeats(false);
        timer.start();
    }

    private void handleSuccess(GuideResponse response)
    {
        if (!running || panel == null)
        {
            return;
        }
        conversation.addAssistantMessage(response.getAnswer());
        panel.addGuideResponse(response);
        panel.setLoading(false);
    }

    private void handleError(GuideApiException error)
    {
        if (!running || panel == null)
        {
            return;
        }
        panel.addError(error.getMessage());
        panel.setLoading(false);
    }

    private void routeFromPanel(VerifiedLocation destination)
    {
        IntegrationStatus integrations = integrationStatus();
        if (integrations.isShortestPathReady())
        {
            mapMarkerController.route(destination);
            panel.setStatus("Shortest Path route set for " + destination.getName() +
                ". Open the world map to view it.");
        }
        else
        {
            mapMarkerController.show(destination);
            panel.setStatus(shortestPathFallbackMessage(integrations));
        }
    }

    private void clearConversation()
    {
        if (guideService != null)
        {
            guideService.clearContext();
        }
        conversation.clear();
        automaticRouteGeneration++;
        lastTravelDestination = null;
        sessionDestinations.clear();
        if (mapMarkerController != null)
        {
            mapMarkerController.clear();
        }
    }

    private IntegrationStatus integrationStatus()
    {
        boolean shortestPathInstalled = false;
        boolean shortestPathActive = false;
        for (Plugin candidate : pluginManager.getPlugins())
        {
            if ("Shortest Path".equalsIgnoreCase(candidate.getName()))
            {
                shortestPathInstalled = true;
                shortestPathActive = pluginManager.isPluginActive(candidate);
                break;
            }
        }

        boolean playerContextEnabled = config.shareAllContext() || config.shareLocation() ||
            config.shareSkills() || config.shareCompletedQuests() || config.shareInventory() ||
            config.shareEquipment() || config.shareBank() || config.shareSlayerTask();
        return IntegrationStatus.evaluate(shortestPathInstalled, shortestPathActive,
            config.enableExternalRequests(), config.openAiApiKey(), playerContextEnabled);
    }

    private void refreshIntegrationStatus()
    {
        IntegrationStatus integrations = integrationStatus();
        SwingUtilities.invokeLater(() ->
        {
            if (panel != null)
            {
                panel.setIntegrationStatus(integrations);
                if (playerContextProvider != null)
                {
                    panel.setBankContextStatus(playerContextProvider.isBankSharingEnabled(),
                        playerContextProvider.hasBankSnapshot());
                }
            }
        });
    }

    private static String shortestPathFallbackMessage(IntegrationStatus integrations)
    {
        return integrations.getShortestPath() == IntegrationStatus.ShortestPath.DISABLED
            ? "Shortest Path is disabled. I added a verified map marker instead."
            : "Shortest Path is not installed. I added a verified map marker instead.";
    }

    private static String normalizeDestination(String value)
    {
        return value.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
