package fr.voidscythe;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Petit planificateur de tâches côté serveur (en ticks). */
public final class Scheduler {
    private static final class Task {
        int delay;
        final Runnable run;
        Task(int d, Runnable r) { delay = d; run = r; }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private Scheduler() {}

    public static void later(int ticks, Runnable r) {
        TASKS.add(new Task(Math.max(1, ticks), r));
    }

    public static void tick() {
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (--t.delay <= 0) { due.add(t); it.remove(); }
        }
        for (Task t : due) {
            try { t.run.run(); } catch (Exception ex) { ex.printStackTrace(); }
        }
    }
}
