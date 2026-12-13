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
import br.local.navega.model.FileRecord;
import br.local.navega.util.FormatUtil;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.SplitPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;

import java.util.ArrayList;
import java.util.List;

public final class MainView {
    private static final int PAGE = AppConfig.PAGE_SIZE;
    private static final Color STATUS_NORMAL = new Color(0.65f, 0.70f, 0.78f, 1f);
    private static final Color STATUS_ERROR = new Color(0.95f, 0.48f, 0.48f, 1f);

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

    private Database db;
    private FileDao fileDao;
    private DirectoryDao directoryDao;
    private String dbPath;
    private DirNode selectedDir;
    private int offset;
    private long queryToken;

    public MainView(Stage stage, Skin skin, DbExecutor dbExecutor) {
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
        top.add(dbField).width(560f).padRight(8f);

        TextButton openButton = new TextButton("Abrir", skin);
        TextButton reloadButton = new TextButton("Recarregar", skin);
        openButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                openDatabase(dbField.getText());
            }
        });
        reloadButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                openDatabase(dbPath != null ? dbPath : dbField.getText());
            }
        });
        top.add(openButton).padRight(6f);
        top.add(reloadButton).padRight(12f);

        summary = new Label("", skin, "small");
        top.add(summary).expandX().right();
        root.add(top).growX().row();

        directoryPane = new DirectoryPane(skin);
        filesPane = new FilesPane(
            skin,
            this::showDetails,
            () -> loadPage(offset - PAGE),
            () -> loadPage(offset + PAGE)
        );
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
        status = new Label("Pronto.", skin, "small");
        status.setColor(STATUS_NORMAL);
        bottom.add(status).left().expandX();
        root.add(bottom).growX();

        detailsPane.show(null);
        openDatabase(AppConfig.resolveDefaultDbPath());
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
        selectedDir = null;
        offset = 0;
        queryToken++;
        setStatus("Abrindo banco: " + target + " ...", false);

        dbExecutor.run(() -> {
            Database database = new Database(target);
            FileDao fdao = new FileDao(database);
            DirectoryDao ddao = new DirectoryDao(database);
            Stats stats = fdao.stats();
            List<DirAgg> dirs = ddao.allParentDirs();
            DirNode tree = DirectoryTreeBuilder.build(dirs);
            return new Snapshot(database, fdao, ddao, stats, tree, database.path());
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

        Stats stats = snapshot.stats();
        summary.setText(stats.totalFiles() + " arquivo(s) • "
            + FormatUtil.bytes(stats.totalBytes()) + " • "
            + stats.duplicates() + " duplicata(s)");
        setStatus("Banco aberto: " + dbPath, false);
        directoryPane.setTree(snapshot.tree(), this::onDirectorySelected);
    }

    private void onDirectorySelected(DirNode node) {
        if (node == null) {
            return;
        }
        selectedDir = node;
        offset = 0;
        loadPage(0);
    }

    private void loadPage(int requestedOffset) {
        if (selectedDir == null || fileDao == null) {
            return;
        }
        final DirNode dir = selectedDir;
        final FileDao dao = fileDao;
        final int pageOffset = Math.max(0, requestedOffset);
        final int limit = PAGE;
        final long token = ++queryToken;

        filesPane.setLoading("Carregando...");
        dbExecutor.run(() -> {
            long total = dao.countByParent(dir.path());
            List<FileRecord> records = dao.pageByParent(dir.path(), limit, pageOffset);
            return new Page(total, records, pageOffset);
        }, page -> {
            if (token != queryToken) {
                return;
            }
            offset = page.offset();
            filesPane.showPage(page.records(), page.total(), page.offset());
            setStatus("Diretório: " + dir.path() + " — " + page.total() + " arquivo(s)", false);
        }, error -> {
            if (token != queryToken) {
                return;
            }
            setStatus("Falha ao listar arquivos: " + rootMessage(error), true);
        });
    }

    private void showDetails(FileRecord record) {
        detailsPane.show(record);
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

    private record Snapshot(
        Database database,
        FileDao fileDao,
        DirectoryDao directoryDao,
        Stats stats,
        DirNode tree,
        String path
    ) {
    }

    private record Page(long total, List<FileRecord> records, int offset) {
    }
}
