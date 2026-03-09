import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * Lesson 8: Thread Pools and ExecutorService
 *
 * WHY RAW THREADS ARE EXPENSIVE:
 *   - Default stack size is ~512KB–1MB per thread.
 *   - OS thread creation involves kernel calls (~50–100 microseconds).
 *   - Thousands of threads cause expensive context switches.
 *
 * Thread Pools solve this: pre-create N threads, maintain a task queue.
 * Idle threads pick up tasks automatically — no creation/destruction overhead.
 *
 * Five factory methods in Executors:
 *   newFixedThreadPool(n)      — bounded pool, n threads always
 *   newCachedThreadPool()      — elastic, creates/reuses on demand
 *   newSingleThreadExecutor()  — one thread, sequential execution
 *   newScheduledThreadPool(n)  — delayed & periodic tasks
 *   newWorkStealingPool()      — ForkJoinPool, parallel work stealing
 *
 * Key concepts also covered:
 *   - submit(Callable) → Future<V>
 *   - future.get() and future.get(timeout, unit)
 *   - TimeoutException and task cancellation
 *   - Proper shutdown pattern
 */
public class ThreadPools {

    public static void main(String[] args) throws Exception {

        System.out.println("======================================================");
        System.out.println("  Lesson 8: Thread Pools and ExecutorService");
        System.out.println("======================================================\n");

        demoFixedThreadPool();
        demoCachedThreadPool();
        demoSingleThreadExecutor();
        demoScheduledThreadPool();
        demoFutureAndCallable();
        demoTimedGet();
        demoWorkStealingPool();
        demoShutdownPattern();

        System.out.println("=== Lesson 8 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // 1. newFixedThreadPool(n) — Bounded Pool
    //
    // Exactly n threads, always. No more, no less.
    // Extra tasks wait in an unbounded LinkedBlockingQueue.
    // A thread that dies from an exception is replaced.
    // Best for: CPU-bound work — n = availableProcessors().
    // ----------------------------------------------------------------
    static void demoFixedThreadPool() throws InterruptedException {
        System.out.println("--- 1. newFixedThreadPool(4) ---");

        ExecutorService pool = Executors.newFixedThreadPool(4);

        for (int i = 1; i <= 6; i++) {
            final int task = i;
            pool.submit(() -> {
                System.out.println("  [" + Thread.currentThread().getName()
                        + "] running task " + task);
                simulateWork(80);
            });
        }

        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("  All tasks done. (Only 4 threads were active at once.)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 2. newCachedThreadPool() — Elastic Pool
    //
    // Creates new threads on demand; reuses idle threads.
    // Idle threads expire after 60 seconds.
    // Best for: many short-lived I/O-bound tasks.
    // Risk: burst of tasks can create thousands of threads.
    // ----------------------------------------------------------------
    static void demoCachedThreadPool() throws InterruptedException {
        System.out.println("--- 2. newCachedThreadPool() ---");

        ExecutorService pool = Executors.newCachedThreadPool();

        for (int i = 1; i <= 5; i++) {
            final int task = i;
            pool.submit(() -> {
                System.out.println("  [" + Thread.currentThread().getName()
                        + "] task " + task);
                simulateWork(30);
            });
        }

        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("  CachedPool: threads created on demand, reused when idle.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 3. newSingleThreadExecutor() — Sequential Execution
    //
    // One thread. Tasks run in submission order, never concurrently.
    // If the thread dies, a replacement is created automatically.
    // Best for: ordered logging, sequential DB writes, strict ordering.
    // ----------------------------------------------------------------
    static void demoSingleThreadExecutor() throws InterruptedException {
        System.out.println("--- 3. newSingleThreadExecutor() ---");

        ExecutorService pool = Executors.newSingleThreadExecutor();

        for (int i = 1; i <= 4; i++) {
            final int task = i;
            pool.submit(() -> {
                System.out.println("  [" + Thread.currentThread().getName()
                        + "] task " + task + "  (sequential — never overlaps)");
                simulateWork(50);
            });
        }

        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 4. newScheduledThreadPool(n) — Delayed & Periodic Tasks
    //
    // schedule()              — one-shot after a delay
    // scheduleAtFixedRate()   — period measured from START of each run
    // scheduleWithFixedDelay()— period measured from END   of each run
    //
    // Rate vs Delay example:
    //   Task takes 800ms, period = 1s
    //   Rate  : next starts 200ms after previous STARTED  (tight spacing)
    //   Delay : next starts 1s   after previous FINISHED  (breathing room)
    // ----------------------------------------------------------------
    static void demoScheduledThreadPool() throws InterruptedException {
        System.out.println("--- 4. newScheduledThreadPool(2) ---");

        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

        // One-shot after 200 ms
        scheduler.schedule(
            () -> System.out.println("  [OneShot] fired after 200 ms delay"),
            200, TimeUnit.MILLISECONDS
        );

        // Fixed-rate: every 150 ms, starting immediately
        ScheduledFuture<?> rateTask = scheduler.scheduleAtFixedRate(
            () -> System.out.println("  [FixedRate]  tick at "
                    + System.currentTimeMillis() % 10_000),
            0, 150, TimeUnit.MILLISECONDS
        );

        // Fixed-delay: 150 ms gap BETWEEN runs
        ScheduledFuture<?> delayTask = scheduler.scheduleWithFixedDelay(
            () -> System.out.println("  [FixedDelay] tick at "
                    + System.currentTimeMillis() % 10_000),
            0, 150, TimeUnit.MILLISECONDS
        );

        Thread.sleep(500); // let them run a few times
        rateTask.cancel(false);
        delayTask.cancel(false);
        scheduler.shutdown();
        scheduler.awaitTermination(2, TimeUnit.SECONDS);
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 5. Future and Callable — submit(Callable) → Future<V>
    //
    // get() blocks until result is ready, then returns it.
    // ----------------------------------------------------------------
    static void demoFutureAndCallable() throws Exception {
        System.out.println("--- 5. Future and Callable ---");

        ExecutorService pool = Executors.newFixedThreadPool(3);

        Future<Integer> f1 = pool.submit(() -> {
            simulateWork(100);
            return 42;
        });

        Future<Integer> f2 = pool.submit(() -> {
            simulateWork(80);
            return 100;
        });

        Integer v1 = f1.get(); // blocks until result is ready
        Integer v2 = f2.get();
        System.out.println("  f1.get() = " + v1);  // 42
        System.out.println("  f2.get() = " + v2);  // 100
        System.out.println("  Sum      = " + (v1 + v2)); // 142

        pool.shutdown();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 6. Timed get() — don't wait forever
    //
    // get(timeout, unit) throws TimeoutException if the task
    // doesn't finish in time. Cancel the task and move on.
    // ----------------------------------------------------------------
    static void demoTimedGet() throws Exception {
        System.out.println("--- 6. Timed future.get(timeout, unit) ---");

        ExecutorService pool = Executors.newSingleThreadExecutor();

        Future<String> slowTask = pool.submit(() -> {
            simulateWork(2000); // deliberately slow
            return "done";
        });

        try {
            String result = slowTask.get(300, TimeUnit.MILLISECONDS);
            System.out.println("  Result: " + result);
        } catch (TimeoutException e) {
            slowTask.cancel(true); // interrupt the running task
            System.out.println("  Task took too long — cancelled!");
        }

        pool.shutdownNow();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 7. newWorkStealingPool() — ForkJoin / Work Stealing (Java 8+)
    //
    // Creates a ForkJoinPool with parallelism = availableProcessors().
    // Idle worker threads "steal" tasks from busy workers' queues.
    // Best for: parallel, divide-and-conquer, recursive workloads.
    // Note: tasks may run in any order; no guaranteed submission order.
    // ----------------------------------------------------------------
    static void demoWorkStealingPool() throws InterruptedException {
        System.out.println("--- 7. newWorkStealingPool() ---");

        ExecutorService pool = Executors.newWorkStealingPool();
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 1; i <= 8; i++) {
            final int n = i;
            futures.add(pool.submit(() -> {
                simulateWork(50);
                System.out.println("  [" + Thread.currentThread().getName()
                        + "] completed task " + n);
                return n * n;
            }));
        }

        int total = 0;
        for (Future<Integer> f : futures) {
            try { total += f.get(); }
            catch (Exception e) { System.err.println("Task failed: " + e.getMessage()); }
        }
        System.out.println("  Sum of squares 1..8 = " + total); // 204

        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 8. Proper Shutdown Pattern
    //
    // shutdown()          — stop accepting new tasks; running tasks finish
    // awaitTermination()  — wait for running tasks to complete
    // shutdownNow()       — interrupt running tasks; returns unstarted ones
    // ----------------------------------------------------------------
    static void demoShutdownPattern() throws InterruptedException {
        System.out.println("--- 8. Proper Shutdown Pattern ---");

        ExecutorService pool = Executors.newFixedThreadPool(2);

        for (int i = 1; i <= 4; i++) {
            final int t = i;
            pool.submit(() -> {
                simulateWork(100);
                System.out.println("  Task " + t + " completed.");
            });
        }

        pool.shutdown(); // no new tasks; running tasks finish

        boolean done = pool.awaitTermination(5, TimeUnit.SECONDS);
        if (!done) {
            // Took too long — interrupt running tasks
            List<Runnable> notStarted = pool.shutdownNow();
            System.out.println("  " + notStarted.size() + " tasks were never started.");
        } else {
            System.out.println("  All tasks finished cleanly.");
        }
        System.out.println();
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
