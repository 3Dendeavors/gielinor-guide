package com.gielinorguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ConversationState
{
    private static final int MAX_MESSAGES = 20;
    private final List<GuideMessage> messages = new ArrayList<>();

    public synchronized void addUserMessage(String text)
    {
        add(new GuideMessage(GuideMessage.Role.USER, text));
    }

    public synchronized void addAssistantMessage(String text)
    {
        add(new GuideMessage(GuideMessage.Role.ASSISTANT, text));
    }

    private void add(GuideMessage message)
    {
        messages.add(message);
        while (messages.size() > MAX_MESSAGES)
        {
            messages.remove(0);
        }
    }

    public synchronized List<GuideMessage> snapshot()
    {
        return Collections.unmodifiableList(new ArrayList<>(messages));
    }

    public synchronized void clear()
    {
        messages.clear();
    }

    public synchronized boolean isEmpty()
    {
        return messages.isEmpty();
    }
}
