package br.local.navega.ui;

import br.local.navega.model.FileRecord;
import br.local.navega.model.SortColumn;
import br.local.navega.util.FormatUtil;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class FilesPane extends Table {
    private static final float W_NAME = 220f;
    private static final float W_CATEGORY = 90f;
    private static final float W_SIZE = 95f;
    private static final float W_STATUS = 120f;
    private static final float W_LABEL = 140f;
    private static final float W_SCORE = 60f;
    private static final float W_DUP = 55f;
    private static final String DEFAULT_EMPTY = "Nenhum arquivo neste diretório.";

    private final Skin skin;
    private final Label title;
    private final Consumer<FileRecord> onSelect;
    private final Consumer<FileRecord> onOpen;
    private final Consumer<SortColumn> onSort;
    private final Table content = new Table();
    private final Table header;
    private final Table rows = new Table();
    private final ScrollPane scroll;
    private final Vector2 rowPos = new Vector2();
    private final List<RowEntry> entries = new ArrayList<>();
    private final Map<SortColumn, Label> headerLabels = new EnumMap<>(SortColumn.class);
    private String emptyMessage = DEFAULT_EMPTY;
    private Table selectedRow;
    private int selectedIndex = -1;
    private boolean focused;

    public FilesPane(Skin skin, Consumer<FileRecord> onSelect, Consumer<FileRecord> onOpen,
                     Consumer<SortColumn> onSort) {
        this.skin = skin;
        this.onSelect = onSelect;
        this.onOpen = onOpen;
        this.onSort = onSort;
        setBackground(skin.getDrawable("panel-bg"));

        title = new Label("Arquivos", skin, "title");
        add(title).left().pad(10f, 12f, 6f, 12f).expandX().row();

        header = new Table(skin);
        header.setBackground(skin.getDrawable("header-bg"));
        addHeader(header, SortColumn.NAME, W_NAME, true);
        addHeader(header, SortColumn.CATEGORY, W_CATEGORY, false);
        addHeader(header, SortColumn.SIZE, W_SIZE, false);
        addHeader(header, SortColumn.STATUS, W_STATUS, false);
        addHeader(header, SortColumn.AI_LABEL, W_LABEL, false);
        addHeader(header, SortColumn.SCORE, W_SCORE, false);
        addHeader(header, SortColumn.DUPLICATE, W_DUP, false);

        content.top().left();
        content.add(header).growX().row();
        rows.top();
        content.add(rows).growX().row();

        scroll = new ScrollPane(content, skin);
        scroll.setFadeScrollBars(false);
        scroll.setScrollingDisabled(false, false);
        add(scroll).grow().pad(0f, 4f, 4f, 4f);
        installScrollFocus();
    }

    public void showPage(List<FileRecord> page, long total) {
        selectedRow = null;
        selectedIndex = -1;
        entries.clear();
        rows.clearChildren();
        for (int i = 0; i < page.size(); i++) {
            FileRecord record = page.get(i);
            Table row = buildRow(record, i);
            entries.add(new RowEntry(record, row));
            rows.add(row).growX().padBottom(1f).row();
        }
        if (page.isEmpty()) {
            rows.add(new Label(emptyMessage, skin, "dim")).pad(20f).row();
        }

        updateTitle(Long.toString(total));
        scroll.setScrollX(0f);
        scroll.setScrollY(0f);
        if (focused && !entries.isEmpty()) {
            selectIndex(0);
        }
    }

    public void setLoading(String message) {
        updateTitle(message);
    }

    public void setEmptyMessage(String message) {
        emptyMessage = message == null || message.isBlank() ? DEFAULT_EMPTY : message;
    }

    public void setSortState(SortColumn active, boolean ascending) {
        for (Map.Entry<SortColumn, Label> entry : headerLabels.entrySet()) {
            String title = headerTitle(entry.getKey());
            if (entry.getKey() == active) {
                title += ascending ? " ↑" : " ↓";
            }
            entry.getValue().setText(title);
        }
    }

    public void clear() {
        selectedRow = null;
        selectedIndex = -1;
        entries.clear();
        rows.clearChildren();
        updateTitle(null);
        scroll.setScrollX(0f);
        scroll.setScrollY(0f);
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
        title.setStyle(skin.get(focused ? "title-focus" : "title", Label.LabelStyle.class));
    }

    private void updateTitle(String suffix) {
        title.setText(suffix == null || suffix.isBlank() ? "Arquivos" : "Arquivos (" + suffix + ")");
    }

    public void selectFirstIfNone() {
        if (selectedIndex < 0 && !entries.isEmpty()) {
            selectIndex(0);
        }
    }

    public boolean selectFirst() {
        if (entries.isEmpty()) {
            return false;
        }
        selectIndex(0);
        return true;
    }

    public boolean selectLast() {
        if (entries.isEmpty()) {
            return false;
        }
        selectIndex(entries.size() - 1);
        return true;
    }

    public boolean openSelected() {
        if (selectedIndex < 0 || selectedIndex >= entries.size()) {
            return false;
        }
        onOpen.accept(entries.get(selectedIndex).record());
        return true;
    }

    public boolean moveSelection(int delta) {
        if (entries.isEmpty()) {
            return false;
        }
        int next = selectedIndex < 0
            ? 0
            : Math.max(0, Math.min(entries.size() - 1, selectedIndex + delta));
        if (next == selectedIndex) {
            return false;
        }
        selectIndex(next);
        return true;
    }

    public void scrollBy(float delta) {
        float y = MathUtils.clamp(
            scroll.getScrollY() + delta, 0f, scroll.getMaxY());
        scroll.setScrollY(y);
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

    private void selectIndex(int index) {
        if (index < 0 || index >= entries.size()) {
            return;
        }
        if (selectedRow != null) {
            selectedRow.setBackground(skin.getDrawable("row-bg"));
        }
        selectedIndex = index;
        RowEntry entry = entries.get(index);
        selectedRow = entry.row();
        selectedRow.setBackground(skin.getDrawable("row-selected"));
        onSelect.accept(entry.record());
        keepNameVisible(selectedRow);
    }

    private void keepNameVisible(Table row) {
        row.localToAscendantCoordinates(content, rowPos);
        if (scroll.getScrollX() > rowPos.x) {
            scroll.setScrollX(Math.max(0f, rowPos.x));
        }
    }

    private void addHeader(Table header, SortColumn column, float width, boolean expand) {
        Label label = new Label(headerTitle(column), skin, "small");
        label.setAlignment(switch (column) {
            case SIZE, SCORE -> Align.right;
            case DUPLICATE -> Align.center;
            default -> Align.left;
        });
        headerLabels.put(column, label);

        Table box = new Table(skin);
        box.setBackground(skin.getDrawable("header-bg"));
        box.add(label).growX().pad(3f, 6f, 3f, 6f);
        box.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                onSort.accept(column);
            }
        });

        if (expand) {
            header.add(box).minWidth(width).growX().fillX();
        } else {
            header.add(box).width(width);
        }
    }

    private static String headerTitle(SortColumn column) {
        return switch (column) {
            case NAME -> "Nome";
            case CATEGORY -> "Categoria";
            case SIZE -> "Tamanho";
            case STATUS -> "Status";
            case AI_LABEL -> "IA Label";
            case SCORE -> "Score";
            case DUPLICATE -> "Dup";
        };
    }

    private Table buildRow(FileRecord record, int index) {
        Table row = new Table(skin);
        row.setBackground(skin.getDrawable("row-bg"));

        Label name = new Label(record.filename(), skin, "default");
        name.setEllipsis(true);
        row.add(name).left().expandX().fillX().minWidth(W_NAME).pad(3f, 6f, 3f, 6f);
        row.add(text(record.category())).width(W_CATEGORY);
        row.add(right(FormatUtil.bytes(record.sizeBytes()))).width(W_SIZE);
        row.add(text(FormatUtil.orDash(record.reviewStatus()))).width(W_STATUS);
        row.add(text(FormatUtil.orDash(record.aiLabel()))).width(W_LABEL);
        row.add(right(record.aiUselessScore() == null ? "—" : record.aiUselessScore() + "%")).width(W_SCORE);
        row.add(text(record.duplicate() ? "dup" : "")).width(W_DUP);

        row.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                selectIndex(index);
                if (getTapCount() == 2) {
                    onOpen.accept(record);
                }
            }
        });
        return row;
    }

    private Label text(String value) {
        Label label = new Label(value == null ? "" : value, skin, "default");
        label.setEllipsis(true);
        return label;
    }

    private Label right(String value) {
        Label label = text(value);
        label.setAlignment(Align.right);
        return label;
    }

    private record RowEntry(FileRecord record, Table row) {
    }
}
