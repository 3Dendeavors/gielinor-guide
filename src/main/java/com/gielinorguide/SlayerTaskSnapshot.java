package com.gielinorguide;

import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

final class SlayerTaskSnapshot
{
    private final String name;
    private final String location;
    private final int initialAmount;
    private final int remainingAmount;

    SlayerTaskSnapshot(String name, String location, int initialAmount, int remainingAmount)
    {
        this.name = name == null ? "" : name.trim();
        this.location = location == null ? "" : location.trim();
        this.initialAmount = Math.max(0, initialAmount);
        this.remainingAmount = Math.max(0, remainingAmount);
    }

    static SlayerTaskSnapshot from(Client client)
    {
        int remaining = client.getVarpValue(VarPlayerID.SLAYER_COUNT);
        if (remaining <= 0)
        {
            return new SlayerTaskSnapshot("", "", 0, 0);
        }
        try
        {
            int taskId = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
            int taskRow;
            if (taskId == 98)
            {
                List<Integer> bossRows = client.getDBRowsByValue(
                    DBTableID.SlayerTaskSublist.ID,
                    DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID,
                    0, client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID));
                if (bossRows.isEmpty())
                {
                    return new SlayerTaskSnapshot("", "", 0, 0);
                }
                taskRow = (Integer) client.getDBTableField(bossRows.get(0),
                    DBTableID.SlayerTaskSublist.COL_TASK, 0)[0];
            }
            else
            {
                List<Integer> taskRows = client.getDBRowsByValue(
                    DBTableID.SlayerTask.ID, DBTableID.SlayerTask.COL_ID, 0, taskId);
                if (taskRows.isEmpty())
                {
                    return new SlayerTaskSnapshot("", "", 0, 0);
                }
                taskRow = taskRows.get(0);
            }
            String taskName = (String) client.getDBTableField(taskRow,
                DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0)[0];
            String taskLocation = "";
            int areaId = client.getVarpValue(VarPlayerID.SLAYER_AREA);
            if (areaId > 0)
            {
                List<Integer> areaRows = client.getDBRowsByValue(
                    DBTableID.SlayerArea.ID, DBTableID.SlayerArea.COL_AREA_ID, 0, areaId);
                if (!areaRows.isEmpty())
                {
                    taskLocation = (String) client.getDBTableField(areaRows.get(0),
                        DBTableID.SlayerArea.COL_AREA_NAME_IN_HELPER, 0)[0];
                }
            }
            return new SlayerTaskSnapshot(taskName, taskLocation,
                client.getVarpValue(VarPlayerID.SLAYER_COUNT_ORIGINAL), remaining);
        }
        catch (RuntimeException exception)
        {
            return new SlayerTaskSnapshot("", "", 0, 0);
        }
    }

    boolean isActive()
    {
        return !name.isEmpty() && remainingAmount > 0;
    }

    String getWikiPageTitle()
    {
        return "Slayer task/" + name;
    }

    String asPlayerContext()
    {
        return "Active Slayer assignment explicitly enabled for this request:\n" +
            "- Task: " + name + "\n" +
            "- Remaining: " + remainingAmount + "\n" +
            "- Initial amount: " + initialAmount + "\n" +
            "- Assigned area: " + (location.isEmpty() ?
                "none specified by RuneLite" : location);
    }
}
