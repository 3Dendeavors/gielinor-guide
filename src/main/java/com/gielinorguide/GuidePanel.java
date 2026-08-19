package com.gielinorguide;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseWheelEvent;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.text.DefaultEditorKit;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.LinkBrowser;

public final class GuidePanel extends PluginPanel
{
    // RuneLite's standard sidebar is narrow. Give HTML its wrapping width before
    // BoxLayout measures the card, otherwise the preferred height is one clipped line.
    private static final int CARD_CONTENT_WIDTH = 190;

    private final JPanel history = new ViewportWidthPanel();
    private final JScrollPane historyScrollPane;
    private final JTextArea input = new JTextArea(3, 20);
    private final JButton sendButton = new JButton("Send");
    private final JButton clearButton = new JButton("Clear");
    private final JProgressBar loading = new JProgressBar();
    private final JLabel status = new JLabel(" ");
    private final JLabel setupStatus = new JLabel();
    private final Consumer<String> questionHandler;
    private final Runnable clearHandler;
    private final Consumer<VerifiedLocation> mapHandler;
    private IntegrationStatus latestIntegrationStatus;
    private boolean bankSharingEnabled;
    private boolean bankSnapshotReady;

    public GuidePanel(Consumer<String> questionHandler, Runnable clearHandler,
        Consumer<VerifiedLocation> mapHandler)
    {
        this.questionHandler = questionHandler;
        this.clearHandler = clearHandler;
        this.mapHandler = mapHandler;

        setLayout(new BorderLayout(0, 8));
        setBorder(new EmptyBorder(8, 8, 8, 8));
        setBackground(ColorScheme.DARK_GRAY_COLOR);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("Gielinor Guide");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        clearButton.setToolTipText("Clear this session's conversation");
        clearButton.addActionListener(event -> clearConversation());
        header.add(title, BorderLayout.WEST);
        header.add(clearButton, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(0, 5));
        top.setOpaque(false);
        top.add(header, BorderLayout.NORTH);
        setupStatus.setOpaque(true);
        setupStatus.setBackground(new Color(48, 62, 52));
        setupStatus.setForeground(Color.WHITE);
        setupStatus.setBorder(new EmptyBorder(5, 7, 5, 7));
        setupStatus.setToolTipText("Gielinor Guide checks integrations without displaying or logging your API key.");
        top.add(setupStatus, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        history.setLayout(new BoxLayout(history, BoxLayout.Y_AXIS));
        history.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        historyScrollPane = new JScrollPane(history);
        historyScrollPane.setBorder(BorderFactory.createEmptyBorder());
        historyScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        historyScrollPane.getVerticalScrollBar().setUnitIncrement(16);
        history.addMouseWheelListener(this::scrollHistory);
        add(historyScrollPane, BorderLayout.CENTER);

        JPanel composer = new JPanel(new BorderLayout(0, 5));
        composer.setOpaque(false);
        input.setLineWrap(true);
        input.setWrapStyleWord(true);
        input.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        input.setForeground(Color.WHITE);
        input.setCaretColor(Color.WHITE);
        input.setBorder(new EmptyBorder(6, 6, 6, 6));
        input.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "guide-send");
        input.getActionMap().put("guide-send", new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent event)
            {
                send();
            }
        });
        input.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), DefaultEditorKit.insertBreakAction);
        JScrollPane inputScroll = new JScrollPane(input);
        inputScroll.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
        composer.add(inputScroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new BorderLayout(5, 0));
        actions.setOpaque(false);
        loading.setIndeterminate(true);
        loading.setVisible(false);
        loading.setPreferredSize(new Dimension(70, 8));
        actions.add(loading, BorderLayout.CENTER);
        sendButton.addActionListener(event -> send());
        actions.add(sendButton, BorderLayout.EAST);

        JPanel lower = new JPanel(new BorderLayout(0, 3));
        lower.setOpaque(false);
        lower.add(actions, BorderLayout.NORTH);
        status.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
        lower.add(status, BorderLayout.SOUTH);
        composer.add(lower, BorderLayout.SOUTH);
        add(composer, BorderLayout.SOUTH);

        addWelcome();
    }

    public void setIntegrationStatus(IntegrationStatus integrationStatus)
    {
        latestIntegrationStatus = integrationStatus;
        renderIntegrationStatus();
    }

    public void setBankContextStatus(boolean sharingEnabled, boolean snapshotReady)
    {
        bankSharingEnabled = sharingEnabled;
        bankSnapshotReady = snapshotReady;
        renderIntegrationStatus();
    }

    private void renderIntegrationStatus()
    {
        IntegrationStatus integrationStatus = latestIntegrationStatus;
        if (integrationStatus == null)
        {
            return;
        }
        String shortestPath;
        switch (integrationStatus.getShortestPath())
        {
            case READY:
                shortestPath = "ready";
                break;
            case DISABLED:
                shortestPath = "disabled";
                break;
            default:
                shortestPath = "not installed";
                break;
        }

        String openAi;
        switch (integrationStatus.getOpenAi())
        {
            case READY:
                openAi = "ready";
                break;
            case KEY_MISSING:
                openAi = "API key missing";
                break;
            default:
                openAi = "off";
                break;
        }

        String bank = !bankSharingEnabled ? "" : bankSnapshotReady
            ? "<br>Bank context: ready"
            : "<br>Bank context: open bank once";
        setupStatus.setText("<html><b>Setup check</b><br>Routes: Shortest Path " + shortestPath +
            "<br>OpenAI Q&amp;A: " + openAi + "<br>Player context: " +
            (integrationStatus.isPlayerContextEnabled() ? "on" : "off") + bank + "</html>");
        setupStatus.setBackground(integrationStatus.isShortestPathReady()
            ? new Color(48, 62, 52) : new Color(91, 70, 42));
    }

    public void addUserMessage(String text)
    {
        addMessage("You", text, new Color(43, 77, 96));
    }

    public void addGuideResponse(GuideResponse response)
    {
        JPanel card = messageCard("Guide", response.getAnswer(), new Color(48, 62, 52));

        if (!response.getDestinations().isEmpty())
        {
            JPanel buttons = new JPanel();
            buttons.setLayout(new BoxLayout(buttons, BoxLayout.Y_AXIS));
            buttons.setOpaque(false);
            buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (VerifiedLocation location : response.getDestinations())
            {
                String buttonText = response.getDestinations().size() == 1
                    ? response.getRouting() == GuideResponse.Routing.ROUTE_NOW
                        ? "Reapply route" : "Route"
                    : "Route: " + location.getName();
                JButton button = new JButton(buttonText);
                button.setAlignmentX(Component.LEFT_ALIGNMENT);
                button.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                    button.getPreferredSize().height));
                button.setToolTipText("Add a verified RuneLite world-map marker for " + location.getName());
                button.addActionListener(event ->
                {
                    mapHandler.accept(location);
                });
                buttons.add(button);
                buttons.add(Box.createVerticalStrut(3));
            }
            card.add(buttons);
        }

        if (!response.getSources().isEmpty())
        {
            JEditorPane sources = htmlPane(sourceHtml(response.getSources()));
            fitHtmlToCard(sources);
            sources.setToolTipText("Open source in your browser");
            card.add(sources);
        }
        addCard(card);
    }

    public void addError(String message)
    {
        addMessage("Guide error", message, new Color(91, 48, 48));
    }

    public void setLoading(boolean isLoading)
    {
        loading.setVisible(isLoading);
        sendButton.setEnabled(!isLoading);
        input.setEnabled(!isLoading);
        clearButton.setEnabled(true);
        status.setText(isLoading ? "Checking the OSRS Wiki and asking OpenAI..." : " ");
        if (!isLoading)
        {
            input.requestFocusInWindow();
        }
    }

    public void setStatus(String message)
    {
        status.setText(message);
    }

    public void clearConversation()
    {
        clearHandler.run();
        history.removeAll();
        addWelcome();
        input.setText("");
        setLoading(false);
        revalidate();
        repaint();
    }

    private void send()
    {
        String question = input.getText().trim();
        if (question.isEmpty() || !sendButton.isEnabled())
        {
            return;
        }
        input.setText("");
        questionHandler.accept(question);
    }

    private void addWelcome()
    {
        JPanel card = messageCard("Guide",
            "Ask an OSRS question. I check the OSRS Wiki before asking OpenAI, and only locally verified destinations get map buttons.\n\n" +
            "External requests and every player-context option start disabled. Configure them in RuneLite settings to begin.",
            new Color(48, 62, 52));
        addCard(card);
    }

    private void addMessage(String speaker, String text, Color background)
    {
        addCard(messageCard(speaker, text, background));
    }

    private JPanel messageCard(String speaker, String text, Color background)
    {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setBackground(background);
        card.setBorder(new EmptyBorder(7, 7, 7, 7));

        JLabel label = new JLabel(speaker);
        label.setForeground(new Color(230, 210, 132));
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(label);
        card.add(Box.createVerticalStrut(4));

        JEditorPane body = htmlPane("<html><body style='font-family:sans-serif;color:#f2f2f2'>" +
            escape(text).replace("\n", "<br>") + "</body></html>");
        fitHtmlToCard(body);
        card.add(body);
        return card;
    }

    private void addCard(JPanel card)
    {
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
        installWheelScrolling(card);
        history.add(card);
        history.add(Box.createVerticalStrut(7));
        history.revalidate();
        SwingUtilities.invokeLater(() ->
        {
            history.doLayout();
            card.scrollRectToVisible(new Rectangle(0,
                Math.max(0, card.getHeight() - 1), 1, 1));
            SwingUtilities.invokeLater(() ->
            {
                historyScrollPane.getViewport().setViewPosition(new Point(0,
                    Math.max(0, history.getHeight() -
                        historyScrollPane.getViewport().getExtentSize().height)));
                historyScrollPane.getVerticalScrollBar().setValue(
                    historyScrollPane.getVerticalScrollBar().getMaximum());
            });
        });
        Timer bottomFollow = new Timer(75, event -> scrollToBottom());
        bottomFollow.setRepeats(false);
        bottomFollow.start();
    }

    private void installWheelScrolling(Component component)
    {
        component.addMouseWheelListener(this::scrollHistory);
        if (component instanceof java.awt.Container)
        {
            for (Component child : ((java.awt.Container) component).getComponents())
            {
                installWheelScrolling(child);
            }
        }
    }

    private void scrollHistory(MouseWheelEvent event)
    {
        JScrollBar bar = historyScrollPane.getVerticalScrollBar();
        int direction = event.getWheelRotation() < 0 ? -1 : 1;
        int increment = bar.getUnitIncrement(direction);
        bar.setValue(bar.getValue() + event.getUnitsToScroll() * increment);
        event.consume();
    }

    private void scrollToBottom()
    {
        history.revalidate();
        historyScrollPane.validate();
        JScrollBar bar = historyScrollPane.getVerticalScrollBar();
        bar.setValue(bar.getMaximum());
        historyScrollPane.getViewport().setViewPosition(new Point(0,
            Math.max(0, history.getPreferredSize().height -
                historyScrollPane.getViewport().getExtentSize().height)));
    }

    private static JEditorPane htmlPane(String html)
    {
        JEditorPane pane = new JEditorPane("text/html", html);
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.setBorder(null);
        pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        pane.addHyperlinkListener(event ->
        {
            if (event.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED)
            {
                LinkBrowser.browse(event.getURL().toString());
            }
        });
        pane.setAlignmentX(Component.LEFT_ALIGNMENT);
        return pane;
    }

    private static void fitHtmlToCard(JEditorPane pane)
    {
        pane.setSize(new Dimension(CARD_CONTENT_WIDTH, Short.MAX_VALUE));
        Dimension preferred = pane.getPreferredSize();
        preferred.width = CARD_CONTENT_WIDTH;
        pane.setPreferredSize(preferred);
        pane.setMinimumSize(new Dimension(0, preferred.height));
        pane.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
    }

    private static String sourceHtml(List<WikiSource> sources)
    {
        StringBuilder html = new StringBuilder("<html><body style='font-family:sans-serif;color:#b8b8b8'><b>Sources</b><br>");
        for (WikiSource source : sources)
        {
            html.append("&#8226; <a style='color:#6fa8dc' href='")
                .append(escape(source.getUrl())).append("'>")
                .append(escape(source.getTitle())).append("</a><br>");
        }
        return html.append("</body></html>").toString();
    }

    private static String escape(String text)
    {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }

    private static final class ViewportWidthPanel extends JPanel implements Scrollable
    {
        @Override
        public Dimension getPreferredScrollableViewportSize()
        {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation,
            int direction)
        {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation,
            int direction)
        {
            return Math.max(16, visibleRect.height - 16);
        }

        @Override
        public boolean getScrollableTracksViewportWidth()
        {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight()
        {
            return false;
        }
    }
}
