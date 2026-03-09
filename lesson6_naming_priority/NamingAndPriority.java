import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lesson 6: Thread Naming and Priority
 *
 * NAMING:
 *   Without meaningful names a thread dump looks like:
 *     Thread-0  at com.example.Worker.doWork(Worker.java:42)
 *     Thread-1  at com.example.Worker.doWork(Worker.java:42)
 *
 *   With good names:
 *     HTTP-Handler-1  at com.example.Worker.doWork(Worker.java:42)
 *     DB-Writer-2     at com.example.Worker.doWork(Worker.java:42)
 *
 *   Always name your threads — debug lives depend on it.
 *
 *   Three ways:
 *     (1) new Thread(runnable, "MyName")      <- preferred
 *     (2) thread.setName("MyName")            <- before start()
 *     (3) super("MyName")  in Thread subclass
 *
 * PRIORITY:
 *   Range  : Thread.MIN_PRIORITY (1) to Thread.MAX_PRIORITY (10)
 *   Default: Thread.NORM_PRIORITY (5)
 *   A hint to the OS scheduler — NOT a guarantee.
 *   Behaviour varies by OS (Windows maps well; Linux largely ignores it).
 *   NEVER use priority as a correctness mechanism.
 *   Invalid priority (<1 or >10) → IllegalArgumentException.
 */
public class NamingAndPriority {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 6: Thread Naming and Priority");
        System.out.println("======================================================\n");

        // ===== NAMING =====
        demoDefaultNames();
        demoNameViaConstructor();
        demoNameViaSetName();
        demoNameViaSuper();
        demoNamedThreadPool();

        // ===== PRIORITY =====
        demoPriorityConstants();
        demoPriorityInfluence();
        demoInvalidPriority();

        System.out.println("=== Lesson 6 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // NAMING 1 — Default names: Thread-0, Thread-1, Thread-2 ...
    //            Hard to distinguish in thread dumps.
    // ----------------------------------------------------------------
    static void demoDefaultNames() throws InterruptedException {
        System.out.println("--- Naming 1: Default names ---");

        Thread t0 = new Thread(() ->
            System.out.println("  Running: " + Thread.currentThread().getName()));
        Thread t1 = new Thread(() ->
            System.out.println("  Running: " + Thread.currentThread().getName()));

        t0.start(); t1.start();
        t0.join();  t1.join();
        System.out.println("  (Hard to tell apart — always use meaningful names!)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // NAMING 2 — Name via constructor argument  <- PREFERRED
    // ----------------------------------------------------------------
    static void demoNameViaConstructor() throws InterruptedException {
        System.out.println("--- Naming 2: Name via constructor (preferred) ---");

        Thread t = new Thread(
            () -> System.out.println("  Running: " + Thread.currentThread().getName()),
            "DataFetcher"
        );
        t.start(); t.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // NAMING 3 — Name via setName() before start()
    // ----------------------------------------------------------------
    static void demoNameViaSetName() throws InterruptedException {
        System.out.println("--- Naming 3: Name via setName() ---");

        Thread t = new Thread(
            () -> System.out.println("  Running: " + Thread.currentThread().getName())
        );
        t.setName("ReportGenerator"); // BEFORE start()
        t.start(); t.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // NAMING 4 — Name via super(name) when extending Thread
    // ----------------------------------------------------------------
    static void demoNameViaSuper() throws InterruptedException {
        System.out.println("--- Naming 4: Name via super(name) in Thread subclass ---");
        new MyWorker("DB-Writer-1").start();
        Thread.sleep(150);
        System.out.println();
    }

    // ----------------------------------------------------------------
    // NAMING 5 — Named threads in a pool via ThreadFactory
    //
    // Default pool names: pool-1-thread-1, pool-1-thread-2 ...
    // ThreadFactory gives them meaningful names for debugging.
    // ----------------------------------------------------------------
    static void demoNamedThreadPool() throws InterruptedException {
        System.out.println("--- Naming 5: Named thread pool via ThreadFactory ---");

        AtomicInteger count = new AtomicInteger(0);

        ExecutorService pool = Executors.newFixedThreadPool(4,
            r -> new Thread(r, "HTTP-Handler-" + count.incrementAndGet())
        );

        for (int i = 1; i <= 4; i++) {
            final int req = i;
            pool.submit(() -> {
                System.out.println("  [" + Thread.currentThread().getName()
                        + "] handling request #" + req);
                simulateWork(40);
            });
        }

        pool.shutdown();
        Thread.sleep(300);
        System.out.println();
    }

    // ----------------------------------------------------------------
    // PRIORITY 1 — Constants and getters/setters
    // ----------------------------------------------------------------
    static void demoPriorityConstants() {
        System.out.println("--- Priority 1: Constants ---");
        System.out.println("  MIN_PRIORITY  : " + Thread.MIN_PRIORITY);   // 1
        System.out.println("  NORM_PRIORITY : " + Thread.NORM_PRIORITY);  // 5
        System.out.println("  MAX_PRIORITY  : " + Thread.MAX_PRIORITY);   // 10

        Thread high = new Thread(() -> {}, "HighPriority");
        Thread low  = new Thread(() -> {}, "LowPriority");
        high.setPriority(Thread.MAX_PRIORITY); // 10
        low.setPriority(Thread.MIN_PRIORITY);  // 1

        System.out.println("  high.getPriority() = " + high.getPriority());
        System.out.println("  low.getPriority()  = " + low.getPriority());
        System.out.println();
    }

    // ----------------------------------------------------------------
    // PRIORITY 2 — Influence on scheduling (busy-count demo)
    //
    // Three threads spin for 200 ms counting increments.
    // The HIGH priority thread SHOULD count more, but results vary
    // by OS and JVM. Priority is a HINT, not a guarantee.
    // NEVER use it to enforce correctness — use synchronisation.
    // ----------------------------------------------------------------
    static void demoPriorityInfluence() throws InterruptedException {
        System.out.println("--- Priority 2: Influence (busy-count for 200 ms) ---");

        Counter high = new Counter("HIGH");
        Counter norm = new Counter("NORM");
        Counter low  = new Counter("LOW ");

        Thread tHigh = new Thread(high::run, "HighPriThread");
        Thread tNorm = new Thread(norm::run, "NormPriThread");
        Thread tLow  = new Thread(low::run,  "LowPriThread");

        tHigh.setPriority(Thread.MAX_PRIORITY);  // 10
        tNorm.setPriority(Thread.NORM_PRIORITY); //  5
        tLow.setPriority(Thread.MIN_PRIORITY);   //  1

        tHigh.start(); tNorm.start(); tLow.start();
        Thread.sleep(200); // let them race
        high.stop(); norm.stop(); low.stop();
        tHigh.join(); tNorm.join(); tLow.join();

        System.out.println("  Counts after 200 ms:");
        System.out.println("    HIGH (" + Thread.MAX_PRIORITY  + "): " + high.count);
        System.out.println("    NORM (" + Thread.NORM_PRIORITY + "): " + norm.count);
        System.out.println("    LOW  (" + Thread.MIN_PRIORITY  + "): " + low.count);
        System.out.println("  Note: results may not always reflect priority (OS-dependent).");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // PRIORITY 3 — Invalid priority throws IllegalArgumentException
    // ----------------------------------------------------------------
    static void demoInvalidPriority() {
        System.out.println("--- Priority 3: Invalid priority ---");
        try {
            new Thread().setPriority(11); // valid range is 1..10
        } catch (IllegalArgumentException e) {
            System.out.println("  Caught IllegalArgumentException"
                    + " — priority must be in range 1..10.");
        }
        System.out.println();
    }

    // ----------------------------------------------------------------
    // Helper classes
    // ----------------------------------------------------------------

    /** Naming via super(name) */
    static class MyWorker extends Thread {
        MyWorker(String name) { super(name); }

        @Override
        public void run() {
            System.out.println("  [" + getName() + "] working...");
            simulateWork(80);
            System.out.println("  [" + getName() + "] done.");
        }
    }

    /** Busy-counting worker for priority demo */
    static class Counter {
        final String  label;
        volatile boolean running = true;
        long count = 0;

        Counter(String label) { this.label = label; }
        void run()  { while (running) count++; }
        void stop() { running = false; }
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
