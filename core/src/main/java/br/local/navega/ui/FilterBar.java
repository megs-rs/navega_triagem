package br.local.navega.ui;

import br.local.navega.model.FileFilter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class FilterBar extends Table {
    private static final String ALL = "Todos";
    private static final long BYTES_PER_MB = 1024L * 1024L;
    private static final List<String> CANONICAL_STATUSES =
        List.of("pending", "keep", "candidate_delete", "quarantined");
    private static final Color ACTIVE_COLOR = new Color(0.45f, 0.82f, 0.56f, 1f);
    private static final Color NORMAL_COLOR = new Color(0.62f, 0.66f, 0.72f, 1f);
    private static final Color ERROR_COLOR = new Color(0.95f, 0.48f, 0.48f, 1f);

    private final Skin skin;
    private final SelectBox<String> category;
    private final SelectBox<String> status;
    private final SelectBox<String> aiLabel;
    private final SelectBox<String> duplicate;
    private final Slider score;
    private final Label scoreValue;
    private final TextField minSize;
    private final TextField search;
    private final CheckBox scope;
    private final Label message;
    private final Consumer<FileFilter> onApply;
    private final Runnable onClear;
    private boolean suppressEvents;

    public FilterBar(Skin skin, Consumer<FileFilter> onApply, Runnable onClear) {
        this.skin = skin;
        this.onApply = onApply;
        this.onClear = onClear;
        setBackground(skin.getDrawable("header-bg"));
        pad(4f, 8f, 4f, 8f);

        category = select();
        status = select();
        aiLabel = select();
        duplicate = select();
        duplicate.setItems(ALL, "Sim", "Não");

        score = new Slider(0f, 100f, 1f, false, skin);
        score.setValue(0f);
        scoreValue = new Label("0%", skin, "small");

        minSize = new TextField("", skin);
        minSize.setMessageText("0");
        search = new TextField("", skin);
        search.setMessageText("nome ou caminho");

        scope = new CheckBox("Só nesta pasta", skin);
        scope.setChecked(true);
        message = new Label("", skin, "small");
        message.setColor(NORMAL_COLOR);

        TextButton apply = new TextButton("Aplicar", skin);
        TextButton clear = new TextButton("Limpar", skin);
        apply.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                applyNow();
            }
        });
        clear.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                resetControls();
                onClear.run();
            }
        });
        score.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, com.badlogic.gdx.scenes.scene2d.Actor actor) {
                scoreValue.setText(Math.round(score.getValue()) + "%");
            }
        });
        scope.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, com.badlogic.gdx.scenes.scene2d.Actor actor) {
                if (!suppressEvents) {
                    applyNow();
                }
            }
        });
        applyOnEnter(minSize);
        applyOnEnter(search);

        Table first = new Table(skin);
        first.add(label("Categoria")).padRight(4f);
        first.add(category).width(120f).padRight(8f);
        first.add(label("Status")).padRight(4f);
        first.add(status).width(120f).padRight(8f);
        first.add(label("IA")).padRight(4f);
        first.add(aiLabel).width(120f).padRight(8f);
        first.add(label("Dup")).padRight(4f);
        first.add(duplicate).width(80f).padRight(8f);
        first.add(scope).padLeft(4f);
        first.add(message).left().expandX().padLeft(12f);
        add(first).growX().row();

        Table second = new Table(skin);
        second.add(label("Score ≥")).padRight(4f);
        second.add(score).width(140f).height(18f).padRight(4f);
        second.add(scoreValue).width(42f).padRight(12f);
        second.add(label("Tam ≥")).padRight(4f);
        second.add(minSize).width(72f).padRight(4f);
        second.add(label("MB")).padRight(12f);
        second.add(label("Busca")).padRight(4f);
        second.add(search).width(240f).expandX().fillX().padRight(8f);
        second.add(apply).padRight(4f);
        second.add(clear);
        add(second).growX();
    }

    public void setOptions(List<String> categories, List<String> statuses, List<String> labels) {
        suppressEvents = true;
        try {
            setItems(category, withAll(categories));
            setItems(status, statusItems(statuses));
            setItems(aiLabel, withAll(labels));
        } finally {
            suppressEvents = false;
        }
    }

    public void resetControls() {
        suppressEvents = true;
        try {
            category.setSelectedIndex(0);
            status.setSelectedIndex(0);
            aiLabel.setSelectedIndex(0);
            duplicate.setSelectedIndex(0);
            score.setValue(0f);
            minSize.setText("");
            search.setText("");
            scope.setChecked(true);
            message.setText("");
            message.setColor(NORMAL_COLOR);
        } finally {
            suppressEvents = false;
        }
    }

    public boolean scopeToDirectory() {
        return scope.isChecked();
    }

    public FileFilter readFilter() {
        String sizeText = minSize.getText().trim();
        Long minBytes = null;
        if (!sizeText.isEmpty()) {
            double megabytes;
            try {
                megabytes = Double.parseDouble(sizeText.replace(',', '.'));
            } catch (NumberFormatException error) {
                showError("Tamanho mínimo inválido.");
                return null;
            }
            if (!Double.isFinite(megabytes) || megabytes < 0) {
                showError("Tamanho mínimo inválido.");
                return null;
            }
            if (megabytes > 0) {
                double bytes = megabytes * BYTES_PER_MB;
                if (bytes > Long.MAX_VALUE) {
                    showError("Tamanho mínimo muito grande.");
                    return null;
                }
                minBytes = (long) Math.ceil(bytes);
            }
        }

        Integer minScore = Math.round(score.getValue());
        if (minScore <= 0) {
            minScore = null;
        }
        Boolean dup = switch (duplicate.getSelectedIndex()) {
            case 1 -> Boolean.TRUE;
            case 2 -> Boolean.FALSE;
            default -> null;
        };
        return new FileFilter(
            selected(category),
            selected(status),
            selected(aiLabel),
            dup,
            minScore,
            minBytes,
            search.getText()
        );
    }

    private void applyNow() {
        FileFilter filter = readFilter();
        if (filter == null) {
            return;
        }
        showActive(filter.active());
        onApply.accept(filter);
    }

    private void showActive(boolean active) {
        if (!active) {
            message.setText("");
            message.setColor(NORMAL_COLOR);
            return;
        }
        message.setText(scope.isChecked() ? "Filtro ativo • pasta" : "Filtro ativo • global");
        message.setColor(ACTIVE_COLOR);
    }

    private void showError(String text) {
        message.setText(text);
        message.setColor(ERROR_COLOR);
    }

    private void applyOnEnter(TextField field) {
        field.addCaptureListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
                    applyNow();
                    return true;
                }
                return false;
            }
        });
    }

    private SelectBox<String> select() {
        SelectBox<String> box = new SelectBox<>(skin);
        box.setItems(ALL);
        return box;
    }

    private Label label(String text) {
        return new Label(text, skin, "small");
    }

    private static String selected(SelectBox<String> box) {
        int index = box.getSelectedIndex();
        return index <= 0 ? null : box.getSelected();
    }

    private static String[] withAll(List<String> values) {
        List<String> items = new ArrayList<>();
        items.add(ALL);
        for (String value : values) {
            if (value != null && !value.isBlank() && !items.contains(value)) {
                items.add(value);
            }
        }
        return items.toArray(String[]::new);
    }

    private static String[] statusItems(List<String> values) {
        List<String> items = new ArrayList<>();
        items.add(ALL);
        items.addAll(CANONICAL_STATUSES);
        for (String value : values) {
            if (value != null && !value.isBlank() && !items.contains(value)) {
                items.add(value);
            }
        }
        return items.toArray(String[]::new);
    }

    private static void setItems(SelectBox<String> box, String[] items) {
        String selected = box.getSelected();
        box.setItems(items);
        int index = 0;
        if (selected != null) {
            for (int i = 0; i < items.length; i++) {
                if (items[i].equals(selected)) {
                    index = i;
                    break;
                }
            }
        }
        box.setSelectedIndex(index);
    }
}
