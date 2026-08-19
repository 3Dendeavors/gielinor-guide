package com.gielinorguide;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

public final class GuideIcons
{
    private GuideIcons()
    {
    }

    public static BufferedImage navigationIcon()
    {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setColor(new Color(31, 111, 83));
        graphics.fillRoundRect(2, 3, 28, 23, 8, 8);
        graphics.setColor(new Color(230, 210, 132));
        graphics.setStroke(new BasicStroke(2.4f));
        graphics.drawLine(8, 10, 24, 10);
        graphics.drawLine(8, 15, 21, 15);
        graphics.drawLine(8, 20, 17, 20);
        graphics.fillPolygon(new int[]{19, 24, 22}, new int[]{25, 25, 30}, 3);
        graphics.dispose();
        return image;
    }

    public static BufferedImage mapMarker()
    {
        BufferedImage image = new BufferedImage(34, 42, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setColor(new Color(20, 20, 20, 230));
        graphics.fillOval(1, 1, 32, 32);
        graphics.fillPolygon(new int[]{6, 28, 17}, new int[]{23, 23, 41}, 3);
        graphics.setColor(new Color(211, 72, 54));
        graphics.fillOval(4, 4, 26, 26);
        graphics.fillPolygon(new int[]{9, 25, 17}, new int[]{21, 21, 37}, 3);
        graphics.setColor(new Color(255, 231, 108));
        graphics.fillOval(11, 11, 12, 12);
        graphics.setColor(Color.WHITE);
        graphics.fillOval(14, 14, 6, 6);
        graphics.dispose();
        return image;
    }
}
