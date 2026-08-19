package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import static org.junit.Assert.assertEquals;

@RunWith(Parameterized.class)
public class QuestionRoutingCorpusTest
{
    private final String question;
    private final String expectedPage;

    public QuestionRoutingCorpusTest(String question, String expectedPage)
    {
        this.question = question;
        this.expectedPage = expectedPage;
    }

    @Parameterized.Parameters(name = "{index}: {0} -> {1}")
    public static Collection<Object[]> questions()
    {
        List<Object[]> cases = new ArrayList<>();
        String[][] skills = {
            {"attack", "Attack"}, {"strength", "Strength"},
            {"defence", "Defence"}, {"range", "Ranged"},
            {"prayer", "Prayer"}, {"magic", "Magic"},
            {"runecrafting", "Runecraft"}, {"construction", "Construction"},
            {"hitpoints", "Hitpoints"}, {"agility", "Agility"},
            {"herblore", "Herblore"}, {"thieving", "Thieving"},
            {"crafting", "Crafting"}, {"fletching", "Fletching"},
            {"slayer", "Slayer"}, {"hunter", "Hunter"},
            {"mining", "Mining"}, {"smithing", "Smithing"},
            {"fishing", "Fishing"}, {"cooking", "Cooking"},
            {"firemaking", "Firemaking"}, {"woodcutting", "Woodcutting"},
            {"farming", "Farming"}, {"sailing", "Sailing"}
        };
        for (String[] skill : skills)
        {
            add(cases, "best way to level " + skill[0] + "?", skill[1] + " training");
            add(cases, "fastest " + skill[0] + " xp at my lvl", skill[1] + " training");
            add(cases, "how should i train " + skill[0], skill[1] + " training");
        }

        add(cases, "how do i get soul reaper axe?", "Soulreaper axe");
        add(cases, "what are revenant ether for usually?", "Revenant ether");
        add(cases, "how do i make full crystal armor", "Crystal armour seed");
        add(cases, "what do i need to craft the crystal armour set", "Crystal armour seed");
        add(cases, "how can i obtain a soulreaper axe", "Soulreaper axe");
        add(cases, "where can i get bowfa", "Bow of faerdhinen");
        add(cases, "how do irons get bofa", "Bow of faerdhinen");
        add(cases, "what drops a whip?", "Abyssal whip");
        add(cases, "how can i get a d scim", "Dragon scimitar");
        add(cases, "where do i obtain a fury ammy", "Amulet of fury");
        add(cases, "how do i get a b ring", "Berserker ring");
        add(cases, "can i buy a ring of wealth", "Ring of wealth");
        add(cases, "where do i get a dueling ring", "Ring of dueling");
        add(cases, "how do i obtain a games neck", "Games necklace");
        add(cases, "how do I get the hell cat?", "Hellcat");
        add(cases, "how can i obtain a pet", "Pet");
        add(cases, "whats teh easiest cosmetic pet to obtain?", "Pet");
        add(cases, "which cosmetic pet is easiest to obtain?", "Pet");
        add(cases, "what do i need for a fire cape", "Fire cape");
        add(cases, "requirements for infernal cape", "Infernal cape");
        add(cases, "which slayer master should I use to farm slayer points best?",
            "Slayer reward point");
        add(cases, "what's the best slayer master for me?", "Slayer Master");
        add(cases, "help me get my slayer helmet", "Slayer helmet");
        add(cases, "how do I get a slayer helm?", "Slayer helmet");
        add(cases, "is Mortimer the best Slayer master for me?", "Mortimer");

        add(cases, "walk me through varrock hard diary", "Varrock Diary#Hard");
        add(cases, "help me complete ardy medium tasks", "Ardougne Diary#Medium");
        add(cases, "what do i need for lumbridge elite diary",
            "Lumbridge & Draynor Diary#Elite");
        add(cases, "which achievement diary should i do next", "Achievement Diary");

        add(cases, "what skills do i need for mm2", "Monkey Madness II");
        add(cases, "what should i do for mm2", "Monkey Madness II");
        add(cases, "what do i need for at first light quest", "At First Light");
        add(cases, "walk me through getting emberlight", "Emberlight");
        add(cases, "am i ready to start monkey madness 2", "Monkey Madness II");
        add(cases, "what are the reqs for dt2", "Desert Treasure II");
        add(cases, "requirements for dragon slayer two", "Dragon Slayer II");
        add(cases, "how do i start rfd", "Recipe for Disaster");
        add(cases, "what stats do i need for sote", "Song of the Elves");
        add(cases, "how do i unlock sotf", "Sins of the Father");
        add(cases, "requirements for wgs", "While Guthix Sleeps");

        add(cases, "how do i get to the GE", "Grand Exchange");
        add(cases, "how od i get to lumby", "Lumbridge");
        add(cases, "fastest route to fally", "Falador");
        add(cases, "ok how do i get to nmz", "Nightmare Zone");
        add(cases, "how do i get to winderdote", "Wintertodt");
        add(cases, "where are the baracuda trials", "Barracuda Trials");
        add(cases, "how do i get to gwd", "God Wars Dungeon");

        add(cases, "how do i start cox", "Chambers of Xeric");
        add(cases, "how do I prepare for cox?", "Chambers of Xeric/Strategies");
        add(cases, "what do i need for tob", "Theatre of Blood/Strategies");
        add(cases, "what should I do to prep for tob?", "Theatre of Blood/Strategies");
        add(cases, "how do i unlock toa", "Tombs of Amascut");
        add(cases, "what do I need to do toa?", "Tombs of Amascut/Strategies");
        add(cases, "what gear for cg", "Corrupted Gauntlet");
        add(cases, "how do perilous moons work", "Moons of Peril");
        add(cases, "how do i unlock colo", "Fortis Colosseum");

        add(cases, "best setup to kill corp", "Corporeal Beast/Strategies");
        add(cases, "what gear should i use for dks", "Dagannoth Kings/Strategies");
        add(cases, "how do i beat kq", "Kalphite Queen/Strategies");
        add(cases, "how do i fight kbd", "King Black Dragon/Strategies");
        add(cases, "help me kill jad", "TzHaar Fight Cave/Strategies");
        add(cases, "best gear for vork", "Vorkath/Strategies");
        add(cases, "how do i beat zulrah", "Zulrah/Strategies");
        add(cases, "setup for muspah boss", "Phantom Muspah/Strategies");
        add(cases, "how do i kill tds", "Tormented Demon/Strategies");
        add(cases, "best gear for demonics", "Demonic gorilla/Strategies");

        add(cases, "what is the best magic gear for my level in my bank", "Armour/Magic armour");
        add(cases, "best mage setup with my stats", "Armour/Magic armour");
        add(cases, "what range armour should i use", "Armour/Ranged armour");
        add(cases, "best ranged gear from my bank", "Armour/Ranged armour");
        add(cases, "what melee equipment should i wear", "Armour/Melee armour");
        add(cases, "best strength gear at my level", "Armour/Melee armour");

        add(cases, "how do i unlock piety", "Piety");
        add(cases, "where do i get rigor", "Rigour");
        add(cases, "requirements for augury", "Augury");
        add(cases, "how do i unlock preserve prayer", "Preserve");

        return cases;
    }

    @Test
    public void selectsIntendedCanonicalWikiPage()
    {
        assertEquals(question, expectedPage, WikiQueryPlanner.plan(question));
    }

    private static void add(List<Object[]> cases, String question, String expected)
    {
        cases.add(new Object[]{question, expected});
    }
}
