package com.gielinorguide;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ConversationStateTest
{
    @Test
    public void retainsOrderedFollowUpContext()
    {
        ConversationState state = new ConversationState();
        state.addUserMessage("Where can I change my hair?");
        state.addAssistantMessage("Visit the Falador Hairdresser.");
        state.addUserMessage("How do I get there from Varrock?");

        List<GuideMessage> messages = state.snapshot();
        assertEquals(3, messages.size());
        assertEquals(GuideMessage.Role.ASSISTANT, messages.get(1).getRole());
        assertEquals("How do I get there from Varrock?", messages.get(2).getText());
    }

    @Test
    public void clearRemovesCurrentSession()
    {
        ConversationState state = new ConversationState();
        state.addUserMessage("hello");
        state.clear();
        assertTrue(state.isEmpty());
    }

    @Test
    public void boundsHistory()
    {
        ConversationState state = new ConversationState();
        for (int i = 0; i < 30; i++)
        {
            state.addUserMessage("message " + i);
        }
        assertEquals(20, state.snapshot().size());
        assertEquals("message 10", state.snapshot().get(0).getText());
    }
}
