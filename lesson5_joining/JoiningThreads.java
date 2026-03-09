/**
 * Lesson 5: Joining Threads — Waiting and Ordering
 *
 * By default, threads run independently. The main thread does not
 * wait for child threads unless you explicitly tell it to.
 * join() = "wait here until THAT thread finishes."
 *
 * Three overloads:
 *   thread.join()               — wait INDEFINITELY until the thread terminates
 *   thread.join(millis)         — wait at most millis milliseconds
 *   thread.join(millis, nanos)  — wait at most millis ms + nanos nanoseconds
 *
 * Key rules:
 *   - join() puts the CALLING thread in WAITING (or TIMED_WAITING) state.
 *   - join() throws InterruptedException if the calling thread is interrupted.
 *   - ALWAYS restore the interrupt flag when catching InterruptedException.
 *
 * Use cases:
 *   1. Without join() — unsafe read of thread results
 *   2. join()         — wait indefinitely
 *   3. join(millis)   — timed wait / timeout
 *   4. Aggregate results from multiple workers
 *   5. Pipeline with enforced sequential ordering
 *   6. InterruptedException handling
 */
public class JoiningThreads {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 5: Joining Threads");
        System.out.println("======================================================\n");

        demoNoJoin();
        demoJoinIndefinite();
        demoJoinWithTimeout();
        demoAggregateResults();
        demoPipeline();
        demoInterruptedException();

        System.out.println("=== Lesson 5 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // DEMO 1 — Without join()
    //
    // Without join(), you cannot safely read results computed by
    // another thread. The writing thread might not have finished yet.
    // ----------------------------------------------------------------
    static void demoNoJoin() throws InterruptedException {
        System.out.println("--- Demo 1: No join() — unsafe result read ---");

        int[] result = new int[1];

        Thread computer = new Thread(() -> {
            simulateWork(200);
            result[0] = 42;
            System.out.println("  [Worker] set result[0] = 42.");
        }, "Worker");

        computer.start();
        // Without join: result[0] is probably still 0!
        System.out.println("  Without join: result[0] = " + result[0]
                + "  <- likely 0 (worker not done yet)");

        computer.join(); // WAIT for computation to finish
        System.out.println("  After  join: result[0] = " + result[0]
                + "  <- guaranteed 42");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 2 — join() indefinitely
    //
    // Calling thread enters WAITING state until the target thread
    // reaches TERMINATED.
    // ----------------------------------------------------------------
    static void demoJoinIndefinite() throws InterruptedException {
        System.out.println("--- Demo 2: join() — wait indefinitely ---");

        Thread worker = new Thread(() -> {
            System.out.println("  [HeavyWorker] starting computation...");
            simulateWork(300);
            System.out.println("  [HeavyWorker] computation done.");
        }, "HeavyWorker");

        worker.start();
        System.out.println("  [Main] waiting via join() ...");
        worker.join(); // main is WAITING until worker is TERMINATED
        System.out.println("  [Main] worker finished — safe to continue.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 3 — join(millis) with timeout
    //
    // After join(millis) returns, ALWAYS check isAlive() to know
    // whether the thread finished normally or the timeout expired.
    // ----------------------------------------------------------------
    static void demoJoinWithTimeout() throws InterruptedException {
        System.out.println("--- Demo 3: join(millis) — timed wait ---");

        Thread slow = new Thread(() -> {
            System.out.println("  [SlowWorker] started (takes 600 ms)...");
            simulateWork(600);
            System.out.println("  [SlowWorker] finally done.");
        }, "SlowWorker");

        slow.start();
        System.out.println("  [Main] joining with 200 ms timeout...");
        slow.join(200); // give it only 200 ms

        if (slow.isAlive()) {
            System.out.println("  [Main] timeout expired! SlowWorker still running. State: "
                    + slow.getState());
        } else {
            System.out.println("  [Main] SlowWorker finished within 200 ms.");
        }

        slow.join(); // wait for it to truly finish before continuing
        System.out.println("  [Main] SlowWorker has now terminated.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 4 — Aggregate results from multiple workers
    //
    // Pattern:
    //  1. Divide work across N threads, each writing to its own slot.
    //  2. join() ALL workers before reading any results.
    //  3. Combine on the main thread.
    // ----------------------------------------------------------------
    static void demoAggregateResults() throws InterruptedException {
        System.out.println("--- Demo 4: Aggregate partial sums from workers ---");

        int[] partials = new int[4];
        Thread[] workers = new Thread[4];

        for (int i = 0; i < 4; i++) {
            final int idx   = i;
            final int start = idx * 25 + 1;
            final int end   = start + 24;

            workers[i] = new Thread(() -> {
                int sum = 0;
                for (int n = start; n <= end; n++) sum += n;
                partials[idx] = sum; // write to private slot — safe
                System.out.println("  [Worker-" + idx + "] sum("
                        + start + ".." + end + ") = " + sum);
            });
            workers[i].start();
        }

        // Wait for ALL workers before reading results
        for (Thread w : workers) w.join();

        int total = 0;
        for (int p : partials) total += p;
        System.out.println("  Sum(1..100) = " + total + "  (expected: 5050)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 5 — Pipeline with enforced sequential ordering
    //
    // Step 2 must not start until Step 1 finishes.
    // Step 3 must not start until Step 2 finishes.
    // Achieved by joining each step before starting the next.
    // ----------------------------------------------------------------
    static void demoPipeline() throws InterruptedException {
        System.out.println("--- Demo 5: Pipeline with enforced ordering ---");

        Thread fetch   = new Thread(() -> {
            System.out.println("  [FetchStep]   Fetching data...");
            simulateWork(100);
            System.out.println("  [FetchStep]   Done.");
        }, "FetchStep");

        Thread process = new Thread(() -> {
            System.out.println("  [ProcessStep] Processing data...");
            simulateWork(100);
            System.out.println("  [ProcessStep] Done.");
        }, "ProcessStep");

        Thread save    = new Thread(() -> {
            System.out.println("  [SaveStep]    Saving results...");
            simulateWork(100);
            System.out.println("  [SaveStep]    Done.");
        }, "SaveStep");

        fetch.start();   fetch.join();   // process won't start until fetch is done
        process.start(); process.join(); // save won't start until process is done
        save.start();    save.join();

        System.out.println("  [Main] Pipeline complete.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // DEMO 6 — InterruptedException
    //
    // join() is a blocking call. If another thread interrupts the
    // joining thread, InterruptedException is thrown.
    //
    // CRITICAL RULE: NEVER swallow InterruptedException silently.
    // ALWAYS restore the interrupt flag:
    //   Thread.currentThread().interrupt();
    // ----------------------------------------------------------------
    static void demoInterruptedException() {
        System.out.println("--- Demo 6: InterruptedException handling ---");

        Thread longJob = new Thread(() -> simulateWork(2000), "LongJob");
        longJob.start();

        Thread joiner = new Thread(() -> {
            try {
                System.out.println("  [Joiner] calling join()...");
                longJob.join(); // will be interrupted
            } catch (InterruptedException e) {
                // Restore the interrupt flag — very important!
                Thread.currentThread().interrupt();
                System.out.println("  [Joiner] join() was interrupted! "
                        + "Restored interrupt flag and handling gracefully.");
            }
        }, "JoinerThread");

        joiner.start();
        simulateWork(100);
        System.out.println("  [Main] Interrupting JoinerThread...");
        joiner.interrupt();

        try { joiner.join(); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        longJob.interrupt();
        try { longJob.join(); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        System.out.println();
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
