package gui;

import javax.swing.SwingWorker;
import java.awt.Component;
import java.util.concurrent.ExecutionException;

/**
 * Runs a slow database task on a background thread and delivers the result on the
 * Swing Event Dispatch Thread (EDT).
 *
 * <p>Swing is single-threaded: database calls must never run on the EDT, and Swing
 * components may only be touched on the EDT.  Every DAO call in the forms goes
 * through this helper:</p>
 *
 * <pre>
 *   Async.run(this,
 *           () -&gt; service.viewResults(regNo),
 *           rows -&gt; fillTable(rows));
 * </pre>
 */
public final class Async {

    /** Work that may throw a checked exception (for example SQLException). */
    public interface Work<T> {
        T run() throws Exception;
    }

    /** Called on the EDT with the successful result. */
    public interface Success<T> {
        void accept(T value);
    }

    /** Called on the EDT when the work fails. */
    public interface Failure {
        void accept(Throwable error);
    }

    private Async() {
    }

    public static <T> void run(Component parent, Work<T> work, Success<T> success) {
        run(parent, work, success, null);
    }

    public static <T> void run(Component parent, Work<T> work,
                               Success<T> success, Failure failure) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.run();
            }

            @Override
            protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    if (failure != null) {
                        failure.accept(cause);
                    } else {
                        UiUtil.showError(parent, cause);
                    }
                }
            }
        }.execute();
    }
}
