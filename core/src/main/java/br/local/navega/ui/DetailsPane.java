package br.local.navega.ui;

import br.local.navega.model.FileRecord;
import br.local.navega.util.FormatUtil;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;

public final class DetailsPane extends Table {
    private static final float KEY_WIDTH = 170f;
    private static final float VALUE_MIN_WIDTH = 140f;

    private final Skin skin;
    private final Label title;
    private final Table content = new Table();
    private final ScrollPane scroll;

    public DetailsPane(Skin skin) {
        this.skin = skin;
        setBackground(skin.getDrawable("panel-bg"));

        title = new Label("Detalhes", skin, "title");
        add(title).left().pad(10f, 12f, 6f, 12f).row();

        content.top().left();
        scroll = new ScrollPane(content, skin);
        scroll.setFadeScrollBars(false);
        scroll.setScrollingDisabled(false, false);
        add(scroll).grow().pad(0f, 4f, 4f, 4f);
        installScrollFocus();

        show(null);
    }

    private void installScrollFocus() {
        addListener(new InputListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                Stage stage = getStage();
                if (stage != null) {
                    stage.setScrollFocus(scroll);
                }
            }

            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                Stage stage = getStage();
                if (stage != null) {
                    stage.setScrollFocus(scroll);
                }
                return false;
            }
        });
    }

    public void setFocused(boolean focused) {
        title.setStyle(skin.get(focused ? "title-focus" : "title", Label.LabelStyle.class));
    }

    public void scrollBy(float delta) {
        float y = MathUtils.clamp(scroll.getScrollY() + delta, 0f, scroll.getMaxY());
        scroll.setScrollY(y);
    }

    public void show(FileRecord record) {
        content.clearChildren();
        if (record == null) {
            Label empty = new Label("Selecione um arquivo para ver os detalhes.", skin, "dim");
            content.add(empty).left().growX().minWidth(220f).pad(16f).row();
            resetScroll();
            return;
        }
        addField("id", Long.toString(record.id()));
        addField("filename", record.filename());
        addWrapped("path", record.path());
        addField("parent_dir", record.parentDir());
        addField("ext", record.ext());
        addField("category", record.category());
        addField("size_bytes", record.sizeBytes() + " (" + FormatUtil.bytes(record.sizeBytes()) + ")");
        addField("mtime", FormatUtil.epoch(record.mtime()));
        addField("atime", FormatUtil.epoch(record.atime()));
        addField("scanned_at", record.scannedAt());
        addWrapped("sha256", FormatUtil.orDash(record.sha256()));
        addField("is_duplicate", record.duplicate() ? "1 (cópia)" : "0 (original)");
        addField("duplicate_group", FormatUtil.orDash(record.duplicateGroup()));
        addField("media_duration_sec", record.mediaDurationSec() == null
            ? "—"
            : String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f s", record.mediaDurationSec()));
        addField("ai_label", FormatUtil.orDash(record.aiLabel()));
        addField("ai_useless_score", record.aiUselessScore() == null ? "—" : record.aiUselessScore() + " / 100");
        addWrapped("ai_summary", FormatUtil.orDash(record.aiSummary()));
        addField("review_status", FormatUtil.orDash(record.reviewStatus()));
        addWrapped("notes", FormatUtil.orDash(record.notes()));
        resetScroll();
    }

    private void addField(String key, String value) {
        addValue(key, value, 2f);
    }

    private void addWrapped(String key, String value) {
        addValue(key, value, 6f);
    }

    private void addValue(String key, String value, float padBottom) {
        addKey(key);
        Label label = new Label(wrapLongValue(value), skin, "default");
        label.setWrap(true);
        label.setAlignment(Align.topLeft);
        content.add(label).left().growX().minWidth(VALUE_MIN_WIDTH)
            .pad(2f, 4f, padBottom, 10f).row();
    }

    private static String wrapLongValue(String value) {
        String text = value == null || value.isBlank() ? "—" : value;
        if (text.contains(" ") || text.length() <= 40) {
            return text;
        }
        StringBuilder wrapped = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (i > 0 && i % 32 == 0) {
                wrapped.append('\n');
            }
            wrapped.append(text.charAt(i));
        }
        return wrapped.toString();
    }

    private void addKey(String key) {
        Label label = new Label(key, skin, "dim");
        label.setEllipsis(true);
        content.add(label).left().top().width(KEY_WIDTH).pad(2f, 12f, 2f, 4f);
    }

    private void resetScroll() {
        scroll.setScrollX(0f);
        scroll.setScrollY(0f);
    }
}
