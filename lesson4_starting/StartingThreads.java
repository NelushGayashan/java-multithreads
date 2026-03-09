/**
 * Lesson 4: Starting Threads — start() vs run()
 *
 * This is the #1 beginner mistake in Java threading:
 * calling run() directly instead of start().
 *
 * start() → Creates a NEW OS-level thread, then calls run() on it.
 *            The calling thread returns IMMEDIATELY and runs in parallel.
 *
 * run()   → Just a regular method call on the CURRENT thread.
 *            No new thread is spawned. Everything runs sequentially.
 *
 * Topics covered:
 *  1. run() vs start() — the critical difference
 *  2. What happens inside start()
 *  3. Calling start() twice → IllegalThreadStateException
 *  4. isAlive() — checking whether a thread is still running
 *  5. Measuring parallel speedup
 */
public class StartingThreads {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 4: Starting Threads — start() vs run()");
        System.out.println("======================================================\n");

        demoRunDirectly();
        demoStartCorrectly();
        demoDoubleStart();
        demoIsAlive();
        demoParallelSpeedup();

        System.out.println("=== Lesson 4 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // DEMO 1 — Calling run() directly (WRONG)
    //
    // Compiles fine, no error — but there is zero concurrency.
    // run() executes on the MAIN thread, exactly like any method call.
    // ----------------------------------------------------------------
    static void demoRunDirectly() {
        System.out.println("--- Demo 1: Calling run() directly — WRONG ---");

        Thread t = new Thread(() -> {
            // With run(): always prints "main"
            // With start(): would print "Thread-0"
            System.out.println("  Task running on: " + Thread.currentThread().getName());
        });

        System.out.println("Calling t.run() ...");
        t.run();  // NOT concurrent — executes on "main" thread
        t.run();  // still "main", can even call it multiple times

        System.out.println("Both ran sequentially on: "
                + Thread.currentThread().getName());
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 2 — Calling start() correctly
    //
    // start() does three things:
    //  1. Validates state (must be NEW)
    //  2. Registers the thread with the JVM scheduler
    //  3. Requests the OS to allocate a native thread → calls run() on it
    //
    // main() returns from start() IMMEDIATELY and continues in PARALLEL.
    // ----------------------------------------------------------------
    static void demoStartCorrectly() throws InterruptedException {
        System.out.println("--- Demo 2: Calling start() correctly ---");

        Thread tA = new Thread(() -> {
            System.out.println("  [Thread-A] running on: "
                    + Thread.currentThread().getName());
            simulateWork(80);
            System.out.println("  [Thread-A] done.");
        }, "Thread-A");

        Thread tB = new Thread(() -> {
            System.out.println("  [Thread-B] running on: "
                    + Thread.currentThread().getName());
            simulateWork(80);
            System.out.println("  [Thread-B] done.");
        }, "Thread-B");

        tA.start(); // spawns OS thread, returns immediately
        tB.start(); // spawns OS thread, returns immediately
        System.out.println("  [Main] Both threads started — running CONCURRENTLY!");

        tA.join(); tB.join();
        System.out.println("  [Main] Both threads finished.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 3 — Calling start() twice → IllegalThreadStateException
    //
    // A thread's state machine is fire-once:
    //   NEW → RUNNABLE → ... → TERMINATED
    // Once TERMINATED, it can NEVER return to NEW.
    // To re-run the same logic, create a NEW Thread with the same Runnable.
    //
    // Internally, start() checks:
    //   if (threadStatus != 0) throw new IllegalThreadStateException();
    // ----------------------------------------------------------------
    static void demoDoubleStart() throws InterruptedException {
        System.out.println("--- Demo 3: Calling start() twice ---");

        Thread t = new Thread(() -> System.out.println("  hello"), "OnceThread");

        t.start();
        t.join();
        System.out.println("  State after first run: " + t.getState()); // TERMINATED

        try {
            t.start(); // THROWS!
        } catch (IllegalThreadStateException e) {
            System.out.println("  Caught IllegalThreadStateException: "
                    + "Cannot restart a terminated thread!");
            System.out.println("  Solution: create a new Thread with the same Runnable.");
        }
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 4 — isAlive()
    //
    // Returns true if the thread has been started but not yet terminated.
    // (state is RUNNABLE, BLOCKED, WAITING, or TIMED_WAITING)
    // Returns false when state is NEW or TERMINATED.
    // ----------------------------------------------------------------
    static void demoIsAlive() throws InterruptedException {
        System.out.println("--- Demo 4: isAlive() ---");

        Thread t = new Thread(() -> simulateWork(300), "SleeperThread");

        System.out.println("  Before start() — isAlive: " + t.isAlive()); // false
        t.start();
        System.out.println("  After  start() — isAlive: " + t.isAlive()); // true
        t.join();
        System.out.println("  After   join() — isAlive: " + t.isAlive()); // false
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 5 — Parallel speedup
    //
    // Sequential: two 200 ms tasks → ~400 ms
    // Parallel  : two 200 ms tasks → ~200 ms  (~2x faster)
    // ----------------------------------------------------------------
    static void demoParallelSpeedup() throws InterruptedException {
        System.out.println("--- Demo 5: Sequential vs Parallel Execution ---");

        // Sequential
        long seqStart = System.currentTimeMillis();
        simulateWork(200);
        simulateWork(200);
        long seqTime = System.currentTimeMillis() - seqStart;

        // Parallel
        long parStart = System.currentTimeMillis();
        Thread w1 = new Thread(() -> simulateWork(200));
        Thread w2 = new Thread(() -> simulateWork(200));
        w1.start(); w2.start();
        w1.join();  w2.join();
        long parTime = System.currentTimeMillis() - parStart;

        System.out.println("  Sequential : ~" + seqTime + " ms");
        System.out.println("  Parallel   : ~" + parTime + " ms");
        System.out.println("  Speedup    : ~" + (seqTime / Math.max(parTime, 1)) + "x");
        System.out.println();
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
