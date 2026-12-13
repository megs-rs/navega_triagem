package br.local.navega.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.SplitPane;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

public final class UiSkin {
    private static final String EXTRA_CHARS = "–—•↑↓←→";

    private UiSkin() {
    }

    public static Skin create() {
        Skin skin = new Skin();

        Texture texture = createWhiteTexture();
        skin.add("white-texture", texture);
        TextureRegion region = new TextureRegion(texture);

        BitmapFont font = generateFont("fonts/DejaVuSans.ttf", 15);
        BitmapFont small = generateFont("fonts/DejaVuSans.ttf", 13);
        BitmapFont big = generateFont("fonts/DejaVuSans-Bold.ttf", 20);
        skin.add("default-font", font);
        skin.add("small-font", small);
        skin.add("big-font", big);

        skin.add("default", new Label.LabelStyle(font, new Color(0.90f, 0.92f, 0.96f, 1f)));
        skin.add("small", new Label.LabelStyle(small, new Color(0.72f, 0.75f, 0.80f, 1f)));
        skin.add("dim", new Label.LabelStyle(font, new Color(0.62f, 0.66f, 0.72f, 1f)));
        skin.add("title", new Label.LabelStyle(big, new Color(0.94f, 0.96f, 1f, 1f)));
        skin.add("title-focus", new Label.LabelStyle(big, new Color(0.55f, 0.76f, 1f, 1f)));

        Drawable panelBg = solid(region, rgb(0x14171d), 1, 1);
        Drawable topBg = solid(region, rgb(0x1d2129), 1, 1);
        Drawable headerBg = solid(region, rgb(0x232833), 1, 1);
        Drawable rowBg = solid(region, rgb(0x1a1e25), 1, 1);
        Drawable rowSelected = solid(region, rgb(0x21324f), 1, 1);
        Drawable fieldBg = solid(region, rgb(0x11141a), 1, 1);
        Drawable splitHandle = solid(region, rgb(0x3d4a5e), 8, 8);

        skin.add("panel-bg", panelBg, Drawable.class);
        skin.add("top-bg", topBg, Drawable.class);
        skin.add("header-bg", headerBg, Drawable.class);
        skin.add("row-bg", rowBg, Drawable.class);
        skin.add("row-selected", rowSelected, Drawable.class);
        skin.add("field-bg", fieldBg, Drawable.class);

        Drawable buttonUp = solid(region, rgb(0x2a3342), 1, 1);
        Drawable buttonOver = solid(region, rgb(0x35415a), 1, 1);
        Drawable buttonDown = solid(region, rgb(0x1f2633), 1, 1);

        TextButton.TextButtonStyle buttonStyle = new TextButton.TextButtonStyle();
        buttonStyle.up = buttonUp;
        buttonStyle.over = buttonOver;
        buttonStyle.down = buttonDown;
        buttonStyle.checked = buttonOver;
        buttonStyle.disabled = solid(region, rgb(0x20242b), 1, 1);
        buttonStyle.font = font;
        buttonStyle.fontColor = new Color(0.90f, 0.93f, 0.98f, 1f);
        buttonStyle.downFontColor = Color.WHITE;
        buttonStyle.disabledFontColor = new Color(0.45f, 0.48f, 0.53f, 1f);
        skin.add("default", buttonStyle);

        ScrollPane.ScrollPaneStyle scrollStyle = new ScrollPane.ScrollPaneStyle();
        scrollStyle.background = panelBg;
        scrollStyle.vScroll = solid(region, rgb(0x1b1f27), 8, 8);
        scrollStyle.vScrollKnob = solid(region, rgb(0x3b4558), 8, 8);
        scrollStyle.hScroll = solid(region, rgb(0x1b1f27), 8, 8);
        scrollStyle.hScrollKnob = solid(region, rgb(0x3b4558), 8, 8);
        skin.add("default", scrollStyle);

        SplitPane.SplitPaneStyle splitStyle = new SplitPane.SplitPaneStyle();
        splitStyle.handle = splitHandle;
        skin.add("default-horizontal", splitStyle);
        skin.add("default-vertical", new SplitPane.SplitPaneStyle(splitStyle));
        skin.add("default", splitStyle);

        Tree.TreeStyle treeStyle = new Tree.TreeStyle();
        treeStyle.plus = solid(region, rgb(0x4a5568), 9, 9);
        treeStyle.minus = solid(region, rgb(0x4a5568), 9, 9);
        treeStyle.plusOver = solid(region, rgb(0x6b7fa3), 9, 9);
        treeStyle.minusOver = solid(region, rgb(0x6b7fa3), 9, 9);
        treeStyle.selection = rowSelected;
        treeStyle.over = solid(region, rgb(0x20262f), 1, 1);
        treeStyle.background = panelBg;
        skin.add("default", treeStyle);

        TextField.TextFieldStyle fieldStyle = new TextField.TextFieldStyle();
        fieldStyle.font = font;
        fieldStyle.fontColor = new Color(0.92f, 0.94f, 0.98f, 1f);
        fieldStyle.background = fieldBg;
        fieldStyle.focusedBackground = solid(region, rgb(0x16202e), 1, 1);
        fieldStyle.cursor = solid(region, rgb(0x8fb4ff), 1, 14);
        fieldStyle.selection = rowSelected;
        fieldStyle.messageFontColor = new Color(0.50f, 0.55f, 0.62f, 1f);
        skin.add("default", fieldStyle);

        return skin;
    }

    private static BitmapFont generateFont(String internalPath, int size) {
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.internal(internalPath));
        try {
            FreeTypeFontGenerator.FreeTypeFontParameter parameter = new FreeTypeFontGenerator.FreeTypeFontParameter();
            parameter.size = size;
            parameter.characters = FreeTypeFontGenerator.DEFAULT_CHARS + EXTRA_CHARS;
            parameter.minFilter = Texture.TextureFilter.Linear;
            parameter.magFilter = Texture.TextureFilter.Linear;
            parameter.kerning = true;
            return generator.generateFont(parameter);
        } finally {
            generator.dispose();
        }
    }

    private static Texture createWhiteTexture() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    private static Drawable solid(TextureRegion region, Color color, int minWidth, int minHeight) {
        TextureRegionDrawable drawable = new TextureRegionDrawable(region);
        drawable.setMinWidth(minWidth);
        drawable.setMinHeight(minHeight);
        return drawable.tint(color);
    }

    private static Color rgb(int hex) {
        return new Color(
            ((hex >> 16) & 0xFF) / 255f,
            ((hex >> 8) & 0xFF) / 255f,
            (hex & 0xFF) / 255f,
            1f
        );
    }
}
