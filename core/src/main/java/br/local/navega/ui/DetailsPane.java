package br.local.navega.ui;

import br.local.navega.model.FileRecord;
import br.local.navega.util.FormatUtil;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;

public final class DetailsPane extends Table {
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
        scroll.setScrollingDisabled(true, false);
        add(scroll).grow().pad(0f, 4f, 4f, 4f);

        show(null);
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
            content.add(new Label("Selecione um arquivo para ver os detalhes.", skin, "dim"))
                .left().pad(16f).row();
            scroll.setScrollY(0f);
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
        scroll.setScrollY(0f);
    }

    private void addField(String key, String value) {
        addKey(key);
        Label label = new Label(value == null ? "—" : value, skin, "default");
        label.setEllipsis(true);
        content.add(label).left().growX().pad(2f, 4f, 2f, 10f).row();
    }

    private void addWrapped(String key, String value) {
        addKey(key);
        Label label = new Label(value == null ? "—" : value, skin, "default");
        label.setWrap(true);
        content.add(label).left().width(300f).pad(2f, 4f, 6f, 10f).row();
    }

    private void addKey(String key) {
        content.add(new Label(key, skin, "dim")).left().top().width(125f).pad(2f, 12f, 2f, 4f);
    }
}
