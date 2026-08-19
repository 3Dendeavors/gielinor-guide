package com.gielinorguide;

final class SessionGroundingState
{
    private WikiResult recentWikiResult;

    synchronized void remember(WikiResult result)
    {
        if (result != null && result.isAvailable() && !result.getSources().isEmpty())
        {
            recentWikiResult = result;
        }
    }

    synchronized WikiResult forFollowUp(String question, boolean hasExplicitTarget)
    {
        return !hasExplicitTarget && WikiQueryPlanner.isReferentialFollowUp(question)
            ? recentWikiResult : null;
    }

    synchronized void clear()
    {
        recentWikiResult = null;
    }
}
