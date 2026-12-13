package br.local.navega.db;

import com.badlogic.gdx.Gdx;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class DbExecutor {
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "navega-db");
        thread.setDaemon(true);
        return thread;
    });

    public <T> void run(Callable<T> task, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        executor.submit(() -> {
            try {
                T result = task.call();
                if (Gdx.app != null) {
                    Gdx.app.postRunnable(() -> onSuccess.accept(result));
                }
            } catch (Throwable error) {
                if (Gdx.app != null) {
                    Gdx.app.postRunnable(() -> onError.accept(error));
                }
            }
        });
    }

    public void shutdown() {
        executor.shutdownNow();
        try {
            executor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
