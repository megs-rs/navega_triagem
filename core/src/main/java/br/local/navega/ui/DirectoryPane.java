package br.local.navega.ui;

import br.local.navega.model.DirNode;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class DirectoryPane extends Table {
    private final Skin skin;
    private final Tree<DirNodeNode, DirNode> tree;
    private final Map<DirNode, DirNodeNode> sceneNodes = new IdentityHashMap<>();
    private Consumer<DirNode> onSelect;
    private boolean suppressEvents;

    public DirectoryPane(Skin skin) {
        this.skin = skin;
        setBackground(skin.getDrawable("panel-bg"));

        Label title = new Label("Diretórios", skin, "title");
        add(title).left().pad(10f, 12f, 6f, 12f).row();

        tree = new Tree<>(skin);
        tree.setIndentSpacing(18f);
        tree.setYSpacing(2f);
        ScrollPane scroll = new ScrollPane(tree, skin);
        scroll.setFadeScrollBars(false);
        scroll.setScrollingDisabled(true, false);
        add(scroll).grow().pad(0f, 4f, 4f, 4f);

        tree.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (suppressEvents) {
                    return;
                }
                DirNodeNode selected = tree.getSelectedNode();
                if (selected != null && onSelect != null) {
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
        } finally {
            suppressEvents = false;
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
        return node;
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
