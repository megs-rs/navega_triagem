package br.local.navega;

import br.local.navega.db.DbExecutor;
import br.local.navega.ui.MainView;
import br.local.navega.ui.UiSkin;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

public final class NavegaApp extends ApplicationAdapter {
    private Stage stage;
    private Skin skin;
    private DbExecutor dbExecutor;
    private MainView mainView;

    @Override
    public void create() {
        skin = UiSkin.create();
        stage = new Stage(new ScreenViewport());
        Gdx.input.setInputProcessor(stage);
        dbExecutor = new DbExecutor();
        mainView = new MainView(stage, skin, dbExecutor);
    }

    @Override
    public void render() {
        Gdx.gl.glClearColor(0.06f, 0.07f, 0.09f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        stage.act(Math.min(Gdx.graphics.getDeltaTime(), 1f / 30f));
        stage.draw();
    }

    @Override
    public void resize(int width, int height) {
        if (stage != null) {
            stage.getViewport().update(width, height, true);
        }
    }

    @Override
    public void dispose() {
        if (dbExecutor != null) {
            dbExecutor.shutdown();
        }
        if (mainView != null) {
            mainView.close();
        }
        if (stage != null) {
            stage.dispose();
        }
        if (skin != null) {
            skin.dispose();
        }
    }
}
