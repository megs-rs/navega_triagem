package br.local.navega.ui;

import br.local.navega.model.DirNode;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class DirectoryPane extends Table {
    private final Skin skin;
    private final Label title;
    private final Tree<DirNodeNode, DirNode> tree;
    private final ScrollPane scroll;
    private final Map<DirNode, DirNodeNode> sceneNodes = new IdentityHashMap<>();
    private Consumer<DirNode> onSelect;
    private boolean suppressEvents;

    public DirectoryPane(Skin skin) {
        this.skin = skin;
        setBackground(skin.getDrawable("panel-bg"));

        title = new Label("Diretórios", skin, "title");
        add(title).left().pad(10f, 12f, 6f, 12f).row();

        tree = new Tree<>(skin);
        tree.setIndentSpacing(18f);
        tree.setYSpacing(2f);
        scroll = new ScrollPane(tree, skin);
        scroll.setFadeScrollBars(false);
        scroll.setScrollingDisabled(true, false);
        add(scroll).grow().pad(0f, 4f, 4f, 4f);
        installScrollFocus();

        tree.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (suppressEvents) {
                    return;
                }
                DirNodeNode selected = tree.getSelectedNode();
                if (selected == null) {
                    return;
                }
                if (selected.getChildren().size > 0 && !selected.isExpanded()) {
                    selected.setExpanded(true);
                    tree.layout();
                }
                if (onSelect != null) {
                    onSelect.accept(selected.getValue());
                }
            }
        });
    }

    public void setTree(DirNode root, Consumer<DirNode> onSelect) {
        this.onSelect = onSelect;
        DirNode best = null;
        suppressEvents = true;
        try {
            sceneNodes.clear();
            tree.clearChildren(true);
            scroll.setScrollY(0f);
            if (root == null) {
                return;
            }
            DirNodeNode rootScene = buildNode(root);
            tree.add(rootScene);
            rootScene.setExpanded(true);

            best = findBest(root);
            if (best != null) {
                DirNodeNode scene = sceneNodes.get(best);
                if (scene != null) {
                    expandAncestors(scene);
                    tree.getSelection().set(scene);
                    tree.layout();
                    scrollToNode(scene);
                }
            }
        } finally {
            suppressEvents = false;
        }
        if (best != null && onSelect != null) {
            onSelect.accept(best);
        }
    }

    public void clear() {
        suppressEvents = true;
        try {
            sceneNodes.clear();
            tree.clearChildren(true);
            scroll.setScrollY(0f);
        } finally {
            suppressEvents = false;
        }
    }

    public void setFocused(boolean focused) {
        title.setStyle(skin.get(focused ? "title-focus" : "title", Label.LabelStyle.class));
    }

    public void ensureSelection() {
        if (tree.getSelectedNode() != null) {
            return;
        }
        List<DirNodeNode> visible = visibleNodes();
        if (!visible.isEmpty()) {
            selectNode(visible.get(0));
        }
    }

    public boolean moveSelection(int delta) {
        List<DirNodeNode> visible = visibleNodes();
        if (visible.isEmpty()) {
            return false;
        }
        DirNodeNode selected = tree.getSelectedNode();
        int index = selected == null ? -1 : visible.indexOf(selected);
        int next = index < 0 ? 0 : Math.max(0, Math.min(visible.size() - 1, index + delta));
        if (next == index) {
            return false;
        }
        selectNode(visible.get(next));
        return true;
    }

    public boolean selectFirstVisible() {
        List<DirNodeNode> visible = visibleNodes();
        if (visible.isEmpty()) {
            return false;
        }
        selectNode(visible.get(0));
        return true;
    }

    public boolean selectLastVisible() {
        List<DirNodeNode> visible = visibleNodes();
        if (visible.isEmpty()) {
            return false;
        }
        selectNode(visible.get(visible.size() - 1));
        return true;
    }

    public boolean expandSelected() {
        DirNodeNode selected = tree.getSelectedNode();
        if (selected == null) {
            return false;
        }
        if (!selected.isExpanded() && selected.getChildren().size > 0) {
            selected.setExpanded(true);
            tree.layout();
            scrollToNode(selected);
            return true;
        }
        if (selected.getChildren().size > 0) {
            selectNode(selected.getChildren().first());
            return true;
        }
        return false;
    }

    public boolean collapseSelected() {
        DirNodeNode selected = tree.getSelectedNode();
        if (selected == null) {
            return false;
        }
        if (selected.isExpanded() && selected.getChildren().size > 0) {
            selected.setExpanded(false);
            tree.layout();
            scrollToNode(selected);
            return true;
        }
        DirNodeNode parent = selected.getParent();
        if (parent != null) {
            selectNode(parent);
            return true;
        }
        return false;
    }

    private void selectNode(DirNodeNode node) {
        expandAncestors(node);
        tree.getSelection().set(node);
        tree.layout();
        scrollToNode(node);
    }

    private List<DirNodeNode> visibleNodes() {
        List<DirNodeNode> visible = new ArrayList<>();
        for (DirNodeNode rootNode : tree.getRootNodes()) {
            collectVisible(visible, rootNode);
        }
        return visible;
    }

    private void collectVisible(List<DirNodeNode> out, DirNodeNode node) {
        out.add(node);
        if (node.isExpanded()) {
            for (DirNodeNode child : node.getChildren()) {
                collectVisible(out, child);
            }
        }
    }

    private void scrollToNode(DirNodeNode node) {
        Actor actor = node.getActor();
        if (actor != null) {
            scroll.scrollTo(0f, actor.getY(), tree.getWidth(), actor.getHeight(), false, true);
        }
    }

    private DirNodeNode buildNode(DirNode dir) {
        Label label = new Label(dir.displayName(), skin, "default");
        label.setEllipsis(true);
        DirNodeNode node = new DirNodeNode(label);
        node.setValue(dir);
        sceneNodes.put(dir, node);
        for (DirNode child : dir.children()) {
            if (child.totalFiles() == 0) {
                continue;
            }
            node.add(buildNode(child));
        }
        node.setExpanded(true);
        return node;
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

    private void expandAncestors(DirNodeNode node) {
        DirNodeNode parent = node.getParent();
        while (parent != null) {
            parent.setExpanded(true);
            parent = parent.getParent();
        }
    }

    private DirNode findBest(DirNode node) {
        DirNode best = node;
        for (DirNode child : node.children()) {
            DirNode candidate = findBest(child);
            if (candidate.directFiles() > best.directFiles()
                || (candidate.directFiles() == best.directFiles() && candidate.totalSize() > best.totalSize())) {
                best = candidate;
            }
        }
        return best.totalFiles() > 0 ? best : null;
    }

    public static final class DirNodeNode extends Tree.Node<DirNodeNode, DirNode, Actor> {
        public DirNodeNode(Actor actor) {
            super(actor);
        }
    }
}
