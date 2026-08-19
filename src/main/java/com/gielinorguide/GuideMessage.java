package com.gielinorguide;

import java.util.Objects;

public final class GuideMessage
{
    public enum Role
    {
        USER("user"),
        ASSISTANT("assistant");

        private final String apiName;

        Role(String apiName)
        {
            this.apiName = apiName;
        }

        public String getApiName()
        {
            return apiName;
        }
    }

    private final Role role;
    private final String text;

    public GuideMessage(Role role, String text)
    {
        this.role = Objects.requireNonNull(role);
        this.text = Objects.requireNonNull(text);
    }

    public Role getRole()
    {
        return role;
    }

    public String getText()
    {
        return text;
    }
}
