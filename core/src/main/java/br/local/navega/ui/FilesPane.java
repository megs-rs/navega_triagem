package br.local.navega.ui;

import br.local.navega.model.FileRecord;
import br.local.navega.model.SortColumn;
import br.local.navega.util.FormatUtil;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class FilesPane extends Table {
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
    private final Runnable prevAction;
    private final Runnable nextAction;
    private final Table rows = new Table();
    private final ScrollPane scroll;
    private final Label info;
    private final Label pageInfo;
    private final TextButton prev;
    private final TextButton next;
    private final List<RowEntry> entries = new ArrayList<>();
    private final Map<SortColumn, Label> headerLabels = new EnumMap<>(SortColumn.class);
    private String emptyMessage = DEFAULT_EMPTY;
    private Table selectedRow;
    private int selectedIndex = -1;
    private boolean focused;

    public FilesPane(Skin skin, Consumer<FileRecord> onSelect, Consumer<FileRecord> onOpen,
                     Consumer<SortColumn> onSort, Runnable onPrev, Runnable onNext) {
        this.skin = skin;
        this.onSelect = onSelect;
        this.onOpen = onOpen;
        this.onSort = onSort;
        this.prevAction = onPrev;
        this.nextAction = onNext;
        setBackground(skin.getDrawable("panel-bg"));

        title = new Label("Arquivos", skin, "title");
        info = new Label("", skin, "small");
        add(title).left().pad(10f, 12f, 6f, 4f).expandX();
        add(info).right().pad(10f, 4f, 6f, 12f).row();

        Table header = new Table(skin);
        header.setBackground(skin.getDrawable("header-bg"));
        addHeader(header, SortColumn.NAME, 0f, true);
        addHeader(header, SortColumn.CATEGORY, W_CATEGORY, false);
        addHeader(header, SortColumn.SIZE, W_SIZE, false);
        addHeader(header, SortColumn.STATUS, W_STATUS, false);
        addHeader(header, SortColumn.AI_LABEL, W_LABEL, false);
        addHeader(header, SortColumn.SCORE, W_SCORE, false);
        addHeader(header, SortColumn.DUPLICATE, W_DUP, false);
        add(header).growX().pad(0f, 4f, 0f, 4f).row();

        rows.top();
        scroll = new ScrollPane(rows, skin);
        scroll.setFadeScrollBars(false);
        scroll.setScrollingDisabled(true, false);
        add(scroll).grow().pad(0f, 4f, 0f, 4f).row();

        prev = new TextButton("< Anterior", skin);
        next = new TextButton("Próxima >", skin);
        prev.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                pagePrev();
            }
        });
        next.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                pageNext();
            }
        });
        pageInfo = new Label("", skin, "small");

        Table footer = new Table();
        footer.add(prev).pad(4f);
        footer.add(pageInfo).expandX();
        footer.add(next).pad(4f);
        add(footer).growX().pad(4f, 6f, 6f, 6f);
    }

    public void showPage(List<FileRecord> page, long total, int offset) {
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

        info.setText(total + " arquivo(s)");
        int from = total == 0 ? 0 : offset + 1;
        int to = (int) Math.min(offset + page.size(), total);
        pageInfo.setText(total == 0 ? "0 de 0" : from + "–" + to + " de " + total);
        prev.setDisabled(offset <= 0);
        next.setDisabled(offset + page.size() >= total);
        scroll.setScrollY(0f);
        if (focused && !entries.isEmpty()) {
            selectIndex(0);
        }
    }

    public void setLoading(String message) {
        info.setText(message);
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
        info.setText("");
        pageInfo.setText("");
        prev.setDisabled(true);
        next.setDisabled(true);
        scroll.setScrollY(0f);
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
        title.setStyle(skin.get(focused ? "title-focus" : "title", Label.LabelStyle.class));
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

    public void pagePrev() {
        if (!prev.isDisabled()) {
            prevAction.run();
        }
    }

    public void pageNext() {
        if (!next.isDisabled()) {
            nextAction.run();
        }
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
        scrollToRow(selectedRow);
    }

    private void scrollToRow(Table row) {
        scroll.scrollTo(0f, row.getY(), rows.getWidth(), row.getHeight(), false, true);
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
            header.add(box).growX().fillX();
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
        row.add(name).left().expandX().fillX().pad(3f, 6f, 3f, 6f);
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
