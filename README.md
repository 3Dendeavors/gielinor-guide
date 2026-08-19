# Gielinor Guide

Gielinor Guide is a conversational, Wiki-grounded OSRS guide in a RuneLite side panel. It answers questions, keeps short session context, offers verified map actions, and can use explicitly enabled player context. It never automates gameplay.

This plugin is under local development and is **not RuneLite Plugin Hub approved** until a Plugin Hub pull request is reviewed and merged.

## Features

- Conversation history, multiline input, loading state, clear action, sources, and readable errors.
- OSRS Wiki grounding with bounded expansion for recipes, charging, item uses, comparisons, quests, Achievement Diaries, and Slayer tasks. Topic and page-title checks reject unrelated search results before they can ground an answer.
- Verified map destinations and optional Shortest Path integration, including Wiki-verified interior Slayer-task targets that are reapplied after cave or dungeon map transitions; model-generated coordinates are never trusted.
- Quest and Achievement Diary preparation compares verified blockers with the account, loads training evidence for missing skills, and defers the exact Quest Helper handoff until the player is ready. Quest Helper and Shortest Path then own live completion, steps, highlights, and routes; the player must make the final helper selection because Quest Helper exposes no supported cross-plugin selection command.
- Read-only local checks for selected travel and quest-readiness questions.
- Optional context for location, skills, completed quests, inventory, equipment, bank, and the active Slayer assignment.
- Asynchronous Wiki and OpenAI requests that do not block RuneLite's client thread.

## Local installation and testing

Until Plugin Hub approval, use RuneLite's development client:

Run these commands from the project directory containing `gradlew.bat`, not from the root of the drive.

1. Run `TEST_PLUGIN.bat`.
2. Run `RUN_GIELINOR_GUIDE.bat` and leave its terminal open.
3. In the development client, open **Configuration**, search for **Gielinor Guide**, and enter your OpenAI Platform API key.
4. Review and enable **External requests**.
5. Open the Gielinor Guide sidebar tab.

The project compiles for Java 11. A current JDK is required for local development.

Jagex Accounts cannot use the old username/password form in a local development client. Follow RuneLite's official [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) instructions. Treat `.runelite/credentials.properties` as a secret: never open, copy, upload, or commit it, and remove temporary insecure credential settings after testing.

## OpenAI setup

Create a key on the [OpenAI Platform](https://platform.openai.com/api-keys), then paste it into the masked **OpenAI API key** setting. API usage is billed separately from ChatGPT subscriptions.

The plugin never hardcodes, displays, or logs the key. RuneLite stores configuration values; use a local RuneLite profile with cloud sync disabled if you do not want the key included in profile synchronization. Revoke any exposed key immediately.

## Usage

Example questions:

- `Where can I change my hair?`
- `How do I get to the Grand Exchange?`
- `What skills do I still need for MM2?`
- `How do I make full crystal armour?`
- `What is revenant ether used for?`
- `How can I get more charges for my trident of the swamp?`
- `Help me finish my Slayer task.`
- `Walk me through the Varrock hard diary.`

For bank-aware travel, gear, or Slayer advice, enable the relevant context and open the bank once during the current session.

## Privacy and external services

External requests and every context category start disabled. When external requests are enabled:

- The OSRS Wiki receives the lookup query and normal HTTPS network metadata.
- OpenAI receives the question, up to 20 current-session messages, retrieved Wiki excerpts, resolved destination descriptions, and only the context categories you enabled.
- OpenAI requests use `store: false`; OpenAI's [API data controls](https://developers.openai.com/api/docs/guides/your-data) still apply.

Optional context:

- **Share all player context:** enables every category below.
- **Location:** world tile and plane.
- **Skills:** real skill levels.
- **Completed quests:** completed quest names.
- **Inventory/equipment:** item names and quantities.
- **Bank:** a session-only item snapshot captured when the bank is opened.
- **Slayer assignment:** task name, initial and remaining counts, and assigned area.

Public, private, and clan chat are never read or transmitted. The plugin also does not transmit the account name, credentials, bank PIN, clicks, menus, movement, combat actions, or prayer actions. Conversation and bank snapshots remain in memory for the plugin session.

## Map and gameplay safety

Only locally reviewed or independently Wiki-verified destinations can produce trusted map actions. Arbitrary model coordinates are ignored. Shortest Path may display a route when installed and enabled; otherwise Gielinor Guide uses a normal RuneLite world-map marker. Gielinor Guide may start installed Quest Helper or Shortest Path plugins for a requested guide, but it does not bypass their supported interfaces or perform their actions itself.

The plugin does not click, move, equip items, fight, switch prayers, or interact with menus. Recommendations remain informational.

## Development

Development changes should address recurring failures at the shared query, evidence, context, or routing boundary instead of accumulating prompt-specific patches. Add a narrow reviewed fallback only when the underlying game fact is stable, sourced, and cannot be represented reliably by the generic pipeline. Preserve already-covered behavior and validate the shared path with regression tests.

- `gradlew.bat check` compiles, runs unit tests, and scans publishable files for likely API keys.
- `gradlew.bat tasks --group verification` lists the optional read-only live Wiki checks; they never call OpenAI.
- `gradlew.bat run` launches the RuneLite development client.

Main components:

- `GuidePanel`: Swing side panel.
- `GuideService`: conversation, grounding, and response orchestration.
- `WikiClient`: asynchronous Wiki lookup and bounded topic expanders.
- `OpenAiClient`: asynchronous Responses API client.
- `PlayerContextProvider`: opt-in game-state summaries captured on RuneLite's client thread.
- `LocationResolver` and `MapMarkerController`: trusted destination boundary and map actions.

Distribution must use the official [RuneLite Plugin Hub](https://github.com/runelite/plugin-hub) review process. Do not distribute an unreviewed jar as though it were approved.

## Limitations

- Wiki structure can change, and some niche pages may not expose enough evidence. The guide should state uncertainty; verify important answers using its source links.
- Bank advice is unavailable until the bank has been opened during the current session.
- Slayer guidance depends on an active assignment in the current game state. Interior routing requires a usable map target on the resolved Wiki task page; otherwise the guide falls back to a verified location or entrance.
- Interior travel hazards and protective gear are stated only when the supplied Wiki evidence establishes them. Quest Helper and Shortest Path do not expose every traversed tile or a supported cross-plugin quest-selection command.
- AI answers can be wrong even when grounded. The plugin provides information, not gameplay automation.
