/**
 * Lesson 7: Daemon Threads and ThreadGroup
 *
 * DAEMON THREADS:
 *   The JVM shuts down when ALL non-daemon threads have terminated.
 *   Daemon threads are background service threads the JVM kills
 *   automatically when the program ends — even mid-execution.
 *
 *   Built-in JVM daemons: Garbage Collector, JIT Compiler, Finalizer thread.
 *
 *   Rules:
 *     - setDaemon(true) MUST be called BEFORE start().
 *       Calling it after start() → IllegalThreadStateException.
 *     - A thread created by a daemon thread inherits daemon status.
 *     - Daemon threads should NOT perform I/O or hold resources
 *       because they can be killed at any moment without cleanup.
 *
 * THREAD GROUP:
 *   A named container for threads (and other groups), forming a tree.
 *   Allows bulk operations: interrupt(), activeCount(), setMaxPriority() …
 *   Modern code prefers ExecutorService, but ThreadGroup is still in JDK.
 */
public class DaemonAndThreadGroup {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 7: Daemon Threads and ThreadGroup");
        System.out.println("======================================================\n");

        // ===== DAEMON THREADS =====
        demoDaemonBasics();
        demoHeartbeatDaemon();
        demoSetDaemonAfterStart();
        demoChildInheritsDaemon();

        // ===== THREAD GROUP =====
        demoThreadGroupBasics();
        demoNestedGroups();
        demoBulkInterrupt();

        System.out.println("=== Lesson 7 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // DAEMON 1 — isDaemon() on user vs daemon threads
    // ----------------------------------------------------------------
    static void demoDaemonBasics() {
        System.out.println("--- Daemon 1: isDaemon() checks ---");

        Thread user   = new Thread(() -> {}, "UserThread");
        Thread daemon = new Thread(() -> {}, "DaemonThread");
        daemon.setDaemon(true); // BEFORE start()

        System.out.println("  UserThread   isDaemon: " + user.isDaemon());             // false
        System.out.println("  DaemonThread isDaemon: " + daemon.isDaemon());           // true
        System.out.println("  Main thread  isDaemon: " + Thread.currentThread().isDaemon()); // false
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DAEMON 2 — Heartbeat daemon keeps running while user threads live
    //
    // The heartbeat thread fires every 100 ms.
    // Once UserWork (the only non-daemon thread here) finishes,
    // the JVM may exit — the daemon is killed automatically.
    // ----------------------------------------------------------------
    static void demoHeartbeatDaemon() throws InterruptedException {
        System.out.println("--- Daemon 2: Heartbeat daemon ---");

        Thread heartbeat = new Thread(() -> {
            int tick = 0;
            while (true) {
                System.out.println("  [Heartbeat-" + (++tick) + "] ♥");
                try { Thread.sleep(100); }
                catch (InterruptedException e) { break; }
            }
        }, "HeartbeatMonitor");

        heartbeat.setDaemon(true); // MUST be before start()
        heartbeat.start();

        Thread userWork = new Thread(() -> {
            System.out.println("  [UserWork] Starting 350 ms task...");
            simulateWork(350);
            System.out.println("  [UserWork] Done.");
        }, "UserWork");

        userWork.start();
        userWork.join(); // when UserWork finishes, JVM is free to exit → kills heartbeat
        System.out.println("  [Main] UserWork done. Heartbeat daemon will be killed.");
        Thread.sleep(50);
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DAEMON 3 — setDaemon() AFTER start() → IllegalThreadStateException
    // ----------------------------------------------------------------
    static void demoSetDaemonAfterStart() throws InterruptedException {
        System.out.println("--- Daemon 3: setDaemon() after start() ---");

        Thread t = new Thread(() -> simulateWork(100), "AlreadyStarted");
        t.start();

        try {
            t.setDaemon(true); // WRONG — thread already started
        } catch (IllegalThreadStateException e) {
            System.out.println("  Caught IllegalThreadStateException"
                    + " — must call setDaemon() BEFORE start().");
        }
        t.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DAEMON 4 — Child of daemon thread inherits daemon status
    // ----------------------------------------------------------------
    static void demoChildInheritsDaemon() throws InterruptedException {
        System.out.println("--- Daemon 4: Child inherits daemon status ---");

        Thread[] childRef = new Thread[1];

        Thread parent = new Thread(() -> {
            childRef[0] = new Thread(() -> {}, "ChildOfDaemon");
            childRef[0].start();
            try { childRef[0].join(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "ParentDaemon");

        parent.setDaemon(true);
        parent.start();
        parent.join();

        System.out.println("  ChildOfDaemon.isDaemon() = " + childRef[0].isDaemon()); // true
        System.out.println();
    }

    // ----------------------------------------------------------------
    // GROUP 1 — Creating a ThreadGroup and populating it
    // ----------------------------------------------------------------
    static void demoThreadGroupBasics() throws InterruptedException {
        System.out.println("--- ThreadGroup 1: Create and populate ---");

        ThreadGroup apiGroup = new ThreadGroup("API-Workers");

        Runnable task = () -> {
            System.out.println("  [" + Thread.currentThread().getName()
                    + "] group = " + Thread.currentThread().getThreadGroup().getName());
            simulateWork(80);
        };

        Thread t1 = new Thread(apiGroup, task, "API-1");
        Thread t2 = new Thread(apiGroup, task, "API-2");
        Thread t3 = new Thread(apiGroup, task, "API-3");

        t1.start(); t2.start(); t3.start();
        Thread.sleep(20);

        System.out.println("  Active threads in apiGroup: " + apiGroup.activeCount()); // 3

        t1.join(); t2.join(); t3.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // GROUP 2 — Nested groups (tree structure)
    //
    // root.activeCount() includes threads in ALL descendant sub-groups.
    // ----------------------------------------------------------------
    static void demoNestedGroups() throws InterruptedException {
        System.out.println("--- ThreadGroup 2: Nested groups (tree) ---");

        ThreadGroup root    = new ThreadGroup("App");
        ThreadGroup http    = new ThreadGroup(root, "HTTP");
        ThreadGroup workers = new ThreadGroup(root, "Workers");

        Thread t1 = new Thread(http,    () -> simulateWork(80), "HTTP-1");
        Thread t2 = new Thread(workers, () -> simulateWork(80), "Worker-1");

        t1.start(); t2.start();
        Thread.sleep(20);

        System.out.println("  root.activeCount()    (incl. subtree): "
                + root.activeCount());    // 2
        System.out.println("  http.activeCount()                   : "
                + http.activeCount());    // 1
        System.out.println("  workers.activeCount()                : "
                + workers.activeCount()); // 1

        t1.join(); t2.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // GROUP 3 — group.interrupt() — cancel all threads at once
    // ----------------------------------------------------------------
    static void demoBulkInterrupt() throws InterruptedException {
        System.out.println("--- ThreadGroup 3: group.interrupt() bulk cancel ---");

        ThreadGroup cancelGroup = new ThreadGroup("CancelGroup");
        Thread[] threads = new Thread[3];

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            threads[i] = new Thread(cancelGroup, () -> {
                try {
                    System.out.println("  [Task-" + idx + "] running...");
                    Thread.sleep(10_000); // long task
                } catch (InterruptedException e) {
                    System.out.println("  [Task-" + idx + "] interrupted cleanly!");
                }
            }, "Task-" + i);
            threads[i].start();
        }

        Thread.sleep(50);
        System.out.println("  Interrupting entire group...");
        cancelGroup.interrupt(); // interrupts ALL threads in the group

        for (Thread t : threads) t.join();
        System.out.println("  All threads in group finished.");
        System.out.println();
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
