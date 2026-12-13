package br.local.navega.ui;

import br.local.navega.config.AppConfig;
import br.local.navega.db.Database;
import br.local.navega.db.DbExecutor;
import br.local.navega.db.DirectoryDao;
import br.local.navega.db.FileDao;
import br.local.navega.db.Stats;
import br.local.navega.model.DirAgg;
import br.local.navega.model.DirNode;
import br.local.navega.model.DirectoryTreeBuilder;
import br.local.navega.model.FileFilter;
import br.local.navega.model.FileRecord;
import br.local.navega.model.SortColumn;
import br.local.navega.util.FormatUtil;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.SplitPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainView {
    private static final int PAGE = AppConfig.PAGE_SIZE;
    private static final Color STATUS_NORMAL = new Color(0.65f, 0.70f, 0.78f, 1f);
    private static final Color STATUS_ERROR = new Color(0.95f, 0.48f, 0.48f, 1f);

    private final Stage stage;
    private final Skin skin;
    private final DbExecutor dbExecutor;
    private final Table root = new Table();
    private final List<Database> retired = new ArrayList<>();

    private final TextField dbField;
    private final Label status;
    private final Label summary;
    private final DirectoryPane directoryPane;
    private final FilesPane filesPane;
    private final DetailsPane detailsPane;
    private final FilterBar filterBar;

    private Database db;
    private FileDao fileDao;
    private DirectoryDao directoryDao;
    private String dbPath;
    private DirNode selectedDir;
    private FileFilter currentFilter = FileFilter.NONE;
    private SortColumn sortColumn = SortColumn.SIZE;
    private boolean sortAscending;
    private int offset;
    private long queryToken;
    private Pane focusedPane = Pane.DIRS;

    public MainView(Stage stage, Skin skin, DbExecutor dbExecutor) {
        this.stage = stage;
        this.skin = skin;
        this.dbExecutor = dbExecutor;

        root.setFillParent(true);
        root.setBackground(skin.getDrawable("panel-bg"));
        stage.addActor(root);

        Table top = new Table(skin);
        top.setBackground(skin.getDrawable("top-bg"));
        top.pad(8f, 12f, 8f, 12f);
        top.add(new Label("Banco SQLite:", skin, "default")).padRight(8f);

        dbField = new TextField(AppConfig.resolveDefaultDbPath(), skin);
        dbField.setMessageText("caminho do triagem_hd.db");
        dbField.addCaptureListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
                    openDatabase(dbField.getText());
                    return true;
                }
                return false;
            }
        });
        top.add(dbField).width(560f).padRight(8f);

        TextButton openButton = new TextButton("Abrir", skin);
        TextButton reloadButton = new TextButton("Recarregar", skin);
        openButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                openDatabase(dbField.getText());
                requestFocus(Pane.DIRS);
            }
        });
        reloadButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                openDatabase(dbPath != null ? dbPath : dbField.getText());
                requestFocus(Pane.DIRS);
            }
        });
        top.add(openButton).padRight(6f);
        top.add(reloadButton).padRight(12f);

        summary = new Label("", skin, "small");
        top.add(summary).expandX().right();
        root.add(top).growX().row();

        filterBar = new FilterBar(skin, this::applyFilter, this::clearFilters);
        root.add(filterBar).growX().row();

        directoryPane = new DirectoryPane(skin);
        filesPane = new FilesPane(
            skin,
            this::showDetails,
            this::openFile,
            this::sortBy,
            () -> loadPage(offset - PAGE),
            () -> loadPage(offset + PAGE)
        );
        filesPane.setSortState(sortColumn, sortAscending);
        detailsPane = new DetailsPane(skin);

        SplitPane inner = new SplitPane(filesPane, detailsPane, false, skin);
        inner.setSplitAmount(0.64f);
        inner.setMinSplitAmount(0.30f);
        inner.setMaxSplitAmount(0.85f);

        SplitPane outer = new SplitPane(directoryPane, inner, false, skin);
        outer.setSplitAmount(0.24f);
        outer.setMinSplitAmount(0.10f);
        outer.setMaxSplitAmount(0.55f);
        root.add(outer).grow().row();

        Table bottom = new Table(skin);
        bottom.setBackground(skin.getDrawable("top-bg"));
        bottom.pad(5f, 12f, 5f, 12f);
        status = new Label("Pronto. Filtros acima; setas navegam; duplo clique ou Enter abre o arquivo.", skin, "small");
        status.setColor(STATUS_NORMAL);
        bottom.add(status).left().expandX();
        root.add(bottom).growX();

        addFocusOnClick(directoryPane, Pane.DIRS);
        addFocusOnClick(filesPane, Pane.FILES);
        addFocusOnClick(detailsPane, Pane.DETAILS);
        installKeyboard();

        detailsPane.show(null);
        openDatabase(AppConfig.resolveDefaultDbPath());
        requestFocus(Pane.DIRS);
    }

    public void openDatabase(String path) {
        if (path == null || path.isBlank()) {
            setStatus("Informe o caminho do banco.", true);
            return;
        }
        final String target = path.trim();

        directoryPane.clear();
        filesPane.clear();
        detailsPane.show(null);
        filterBar.resetControls();
        currentFilter = FileFilter.NONE;
        sortColumn = SortColumn.SIZE;
        sortAscending = false;
        filesPane.setSortState(sortColumn, sortAscending);
        selectedDir = null;
        offset = 0;
        queryToken++;
        setStatus("Abrindo banco: " + target + " ...", false);

        dbExecutor.run(() -> {
            Database database = new Database(target);
            FileDao fdao = new FileDao(database);
            DirectoryDao ddao = new DirectoryDao(database);
            Stats stats = fdao.stats();
            List<String> categories = fdao.distinctCategories();
            List<String> statuses = fdao.distinctReviewStatuses();
            List<String> labels = fdao.distinctAiLabels();
            List<DirAgg> dirs = ddao.allParentDirs();
            DirNode tree = DirectoryTreeBuilder.build(dirs);
            return new Snapshot(database, fdao, ddao, stats, tree, database.path(),
                categories, statuses, labels);
        }, this::onDatabaseLoaded, error -> setStatus("Falha ao abrir banco: " + rootMessage(error), true));
    }

    private void onDatabaseLoaded(Snapshot snapshot) {
        if (db != null && db != snapshot.database()) {
            retired.add(db);
        }
        db = snapshot.database();
        fileDao = snapshot.fileDao();
        directoryDao = snapshot.directoryDao();
        dbPath = snapshot.path();
        dbField.setText(dbPath);

        filterBar.setOptions(snapshot.categories(), snapshot.statuses(), snapshot.labels());
        Stats stats = snapshot.stats();
        summary.setText(stats.totalFiles() + " arquivo(s) • "
            + FormatUtil.bytes(stats.totalBytes()) + " • "
            + stats.duplicates() + " duplicata(s)");
        setStatus("Banco aberto: " + dbPath, false);
        directoryPane.setTree(snapshot.tree(), this::onDirectorySelected);
        requestFocus(Pane.DIRS);
    }

    private void onDirectorySelected(DirNode node) {
        if (node == null) {
            return;
        }
        selectedDir = node;
        offset = 0;
        detailsPane.show(null);
        loadPage(0);
    }

    private void loadPage(int requestedOffset) {
        if (selectedDir == null || fileDao == null) {
            return;
        }
        final DirNode dir = selectedDir;
        final FileDao dao = fileDao;
        final FileFilter filter = currentFilter;
        final String parentDir = filterBar.scopeToDirectory() || !filter.active() ? dir.path() : null;
        final SortColumn sort = sortColumn;
        final boolean ascending = sortAscending;
        final int pageOffset = Math.max(0, requestedOffset);
        final int limit = PAGE;
        final long token = ++queryToken;

        filesPane.setLoading("Carregando...");
        filesPane.setEmptyMessage(parentDir == null
            ? "Nenhum arquivo encontrado."
            : filter.active() ? "Nenhum arquivo corresponde aos filtros." : "Nenhum arquivo neste diretório.");
        dbExecutor.run(() -> {
            long total = dao.count(filter, parentDir);
            List<FileRecord> records = dao.page(filter, parentDir, sort, ascending, limit, pageOffset);
            return new Page(total, records, pageOffset);
        }, page -> {
            if (token != queryToken) {
                return;
            }
            offset = page.offset();
            filesPane.showPage(page.records(), page.total(), page.offset());
            String scope = parentDir == null ? "todos os diretórios" : dir.path();
            setStatus("Lista: " + scope + " — " + page.total() + " arquivo(s)"
                + (filter.active() ? " • filtro ativo" : ""), false);
        }, error -> {
            if (token != queryToken) {
                return;
            }
            setStatus("Falha ao listar arquivos: " + rootMessage(error), true);
        });
    }

    private void applyFilter(FileFilter filter) {
        currentFilter = filter == null ? FileFilter.NONE : filter;
        offset = 0;
        loadPage(0);
    }

    private void clearFilters() {
        currentFilter = FileFilter.NONE;
        offset = 0;
        loadPage(0);
    }

    private void sortBy(SortColumn column) {
        if (column == null) {
            return;
        }
        if (column == sortColumn) {
            sortAscending = !sortAscending;
        } else {
            sortColumn = column;
            sortAscending = column.defaultAscending();
        }
        filesPane.setSortState(sortColumn, sortAscending);
        loadPage(0);
    }

    private void showDetails(FileRecord record) {
        detailsPane.show(record);
    }

    private void openFile(FileRecord record) {
        if (record == null) {
            return;
        }
        String pathText = record.path();
        if (pathText == null || pathText.isBlank()) {
            setStatus("Arquivo sem caminho registrado.", true);
            return;
        }
        Path path = Paths.get(pathText);
        if (!Files.exists(path)) {
            setStatus("Arquivo não encontrado: " + pathText, true);
            return;
        }
        try {
            openWithSystem(path);
            setStatus("Abrindo: " + pathText, false);
        } catch (Exception error) {
            setStatus("Falha ao abrir arquivo: " + rootMessage(error), true);
        }
    }

    private static void openWithSystem(Path path) throws IOException {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("linux")) {
            try {
                new ProcessBuilder("xdg-open", path.toString())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
                return;
            } catch (IOException ignored) {
                // sem xdg-open: tenta java.awt.Desktop
            }
        }
        if (Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.OPEN)) {
                desktop.open(path.toFile());
                return;
            }
        }
        throw new IOException("abertura automática não suportada neste sistema");
    }

    private void addFocusOnClick(Actor actor, Pane pane) {
        actor.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (pointer == 0) {
                    requestFocus(pane);
                }
                return false;
            }
        });
    }

    private void installKeyboard() {
        root.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.TAB) {
                    if (stage.getKeyboardFocus() == dbField) {
                        requestFocus(isShiftPressed() ? Pane.DETAILS : Pane.DIRS);
                    } else if (isShiftPressed()) {
                        focusPrevPane();
                    } else {
                        focusNextPane();
                    }
                    return true;
                }
                if (!isPaneFocused()) {
                    return false;
                }
                return handleKey(keycode);
            }
        });
    }

    private boolean isPaneFocused() {
        Actor focus = stage.getKeyboardFocus();
        return focus == directoryPane || focus == filesPane || focus == detailsPane;
    }

    private void focusNextPane() {
        switch (focusedPane) {
            case DIRS -> requestFocus(Pane.FILES);
            case FILES -> requestFocus(Pane.DETAILS);
            case DETAILS -> requestFocus(Pane.DIRS);
        }
    }

    private void focusPrevPane() {
        switch (focusedPane) {
            case DIRS -> requestFocus(Pane.DETAILS);
            case FILES -> requestFocus(Pane.DIRS);
            case DETAILS -> requestFocus(Pane.FILES);
        }
    }

    private static boolean isShiftPressed() {
        return Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
            || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
    }

    private void requestFocus(Pane pane) {
        focusedPane = pane;
        directoryPane.setFocused(pane == Pane.DIRS);
        filesPane.setFocused(pane == Pane.FILES);
        detailsPane.setFocused(pane == Pane.DETAILS);
        switch (pane) {
            case DIRS -> {
                stage.setKeyboardFocus(directoryPane);
                directoryPane.ensureSelection();
            }
            case FILES -> {
                stage.setKeyboardFocus(filesPane);
                filesPane.selectFirstIfNone();
            }
            case DETAILS -> stage.setKeyboardFocus(detailsPane);
        }
    }

    private boolean handleKey(int keycode) {
        switch (focusedPane) {
            case DIRS -> {
                switch (keycode) {
                    case Input.Keys.UP -> directoryPane.moveSelection(-1);
                    case Input.Keys.DOWN -> directoryPane.moveSelection(1);
                    case Input.Keys.LEFT -> directoryPane.collapseSelected();
                    case Input.Keys.RIGHT -> directoryPane.expandSelected();
                    case Input.Keys.HOME -> directoryPane.selectFirstVisible();
                    case Input.Keys.END -> directoryPane.selectLastVisible();
                    case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> {
                        requestFocus(Pane.FILES);
                        return true;
                    }
                    default -> {
                        return false;
                    }
                }
                return true;
            }
            case FILES -> {
                switch (keycode) {
                    case Input.Keys.UP -> filesPane.moveSelection(-1);
                    case Input.Keys.DOWN -> filesPane.moveSelection(1);
                    case Input.Keys.LEFT, Input.Keys.PAGE_UP -> filesPane.pagePrev();
                    case Input.Keys.RIGHT, Input.Keys.PAGE_DOWN -> filesPane.pageNext();
                    case Input.Keys.HOME -> filesPane.selectFirst();
                    case Input.Keys.END -> filesPane.selectLast();
                    case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> {
                        filesPane.openSelected();
                        return true;
                    }
                    default -> {
                        return false;
                    }
                }
                return true;
            }
            case DETAILS -> {
                switch (keycode) {
                    case Input.Keys.UP -> detailsPane.scrollBy(-48f);
                    case Input.Keys.DOWN -> detailsPane.scrollBy(48f);
                    case Input.Keys.PAGE_UP -> detailsPane.scrollBy(-320f);
                    case Input.Keys.PAGE_DOWN -> detailsPane.scrollBy(320f);
                    case Input.Keys.LEFT -> {
                        requestFocus(Pane.FILES);
                        return true;
                    }
                    case Input.Keys.RIGHT, Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> {
                        requestFocus(Pane.DIRS);
                        return true;
                    }
                    default -> {
                        return false;
                    }
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void setStatus(String message, boolean error) {
        status.setText(message);
        status.setColor(error ? STATUS_ERROR : STATUS_NORMAL);
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }

    public void close() {
        for (Database database : retired) {
            database.close();
        }
        retired.clear();
        if (db != null) {
            db.close();
            db = null;
        }
    }

    private enum Pane {
        DIRS,
        FILES,
        DETAILS
    }

    private record Snapshot(
        Database database,
        FileDao fileDao,
        DirectoryDao directoryDao,
        Stats stats,
        DirNode tree,
        String path,
        List<String> categories,
        List<String> statuses,
        List<String> labels
    ) {
    }

    private record Page(long total, List<FileRecord> records, int offset) {
    }
}
