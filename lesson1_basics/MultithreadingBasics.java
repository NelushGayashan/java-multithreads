/**
 * Lesson 1: What Is Multithreading, and Why Should You Care?
 *
 * Demonstrates:
 *  - The main thread (every Java program starts here)
 *  - Shared heap memory vs. private thread stacks
 *  - Race condition — what happens without synchronization
 *  - Thread.sleep()
 *  - Thread.yield()
 *
 * JVM Process
 * ├── Heap (shared by all threads)
 * │   ├── Objects
 * │   └── Class data
 * ├── Thread-1
 * │   ├── Stack (private: local vars, frames)
 * │   └── Program Counter
 * ├── Thread-2
 * │   ├── Stack (private)
 * │   └── Program Counter
 * └── Thread-N ...
 *
 * CONCURRENCY  = multiple tasks make progress over time (may share one CPU)
 * PARALLELISM  = multiple tasks run at the same instant on multiple CPU cores
 */
public class MultithreadingBasics {

    // Shared state on the HEAP — visible to every thread
    static int unsafeCount = 0; // deliberately NOT synchronised (race demo)

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 1: What Is Multithreading?");
        System.out.println("======================================================\n");

        // ----------------------------------------------------------------
        // 1. THE MAIN THREAD
        //    Every Java program begins on the "main" thread, created
        //    automatically by the JVM before your main() runs.
        // ----------------------------------------------------------------
        System.out.println("--- 1. The Main Thread ---");
        Thread main = Thread.currentThread();
        System.out.println("Name     : " + main.getName());       // "main"
        System.out.println("Priority : " + main.getPriority());   // 5  (NORM_PRIORITY)
        System.out.println("Daemon?  : " + main.isDaemon());      // false
        System.out.println();

        // ----------------------------------------------------------------
        // 2. SHARED HEAP vs PRIVATE STACK
        //    Objects created with 'new' live on the heap (shared).
        //    Local variables live on each thread's own stack (private).
        // ----------------------------------------------------------------
        System.out.println("--- 2. Shared Heap vs Private Stack ---");

        SharedCounter counter = new SharedCounter(); // lives on HEAP

        Thread t1 = new Thread(() -> {
            int localVar = 100;  // private to t1's stack
            counter.increment();
            System.out.println("[Thread-1] localVar=" + localVar
                    + "  sharedCounter=" + counter.get());
        }, "Thread-1");

        Thread t2 = new Thread(() -> {
            int localVar = 200;  // completely independent from t1's localVar
            counter.increment();
            System.out.println("[Thread-2] localVar=" + localVar
                    + "  sharedCounter=" + counter.get());
        }, "Thread-2");

        t1.start(); t2.start();
        t1.join();  t2.join();
        System.out.println("Final sharedCounter: " + counter.get() + " (expected: 2)");
        System.out.println();

        // ----------------------------------------------------------------
        // 3. RACE CONDITION
        //    count++ looks like one operation but is actually three steps:
        //      (1) READ  count
        //      (2) ADD   1
        //      (3) WRITE the new value back
        //
        //    Two threads can both read the SAME old value and both write
        //    the same +1 → we lose an increment. This is a RACE CONDITION.
        // ----------------------------------------------------------------
        System.out.println("--- 3. Race Condition (unsynchronised counter) ---");
        System.out.println("Launching 5 threads, each incrementing 1000 times...");

        Thread[] racers = new Thread[5];
        for (int i = 0; i < 5; i++) {
            racers[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) {
                    unsafeCount++; // NOT thread-safe!
                }
            });
            racers[i].start();
        }
        for (Thread r : racers) r.join();

        System.out.println("Expected : 5000");
        System.out.println("Actual   : " + unsafeCount
                + "  <- may differ due to race condition!");
        System.out.println("(Run multiple times — the result changes each run.)");
        System.out.println();

        // ----------------------------------------------------------------
        // 4. Thread.sleep()
        //    Pauses the CURRENT thread for a given duration.
        //    Thread moves to TIMED_WAITING. Does NOT release held locks.
        //    Throws InterruptedException if interrupted while sleeping.
        // ----------------------------------------------------------------
        System.out.println("--- 4. Thread.sleep() ---");
        System.out.println("Sleeping for 500 ms...");
        long before = System.currentTimeMillis();
        Thread.sleep(500);
        System.out.println("Woke up after ~" + (System.currentTimeMillis() - before) + " ms.");
        System.out.println();

        // ----------------------------------------------------------------
        // 5. Thread.yield()
        //    Voluntarily hints to the OS scheduler: "I'm willing to pause
        //    so another thread of equal/higher priority can run."
        //    The OS is free to ignore this hint entirely.
        // ----------------------------------------------------------------
        System.out.println("--- 5. Thread.yield() ---");
        Thread yielder = new Thread(() -> {
            for (int i = 1; i <= 3; i++) {
                System.out.println("  [YieldThread] step " + i);
                Thread.yield(); // politely suggest: let others run
            }
        }, "YieldThread");
        yielder.start();
        yielder.join();
        System.out.println();

        // ----------------------------------------------------------------
        // 6. Sequential vs Parallel — why multithreading matters
        // ----------------------------------------------------------------
        System.out.println("--- 6. Sequential vs Parallel Execution ---");

        long seqStart = System.currentTimeMillis();
        simulateWork(200);
        simulateWork(200);
        long seqTime = System.currentTimeMillis() - seqStart;

        long parStart = System.currentTimeMillis();
        Thread w1 = new Thread(() -> simulateWork(200), "Worker-1");
        Thread w2 = new Thread(() -> simulateWork(200), "Worker-2");
        w1.start(); w2.start();
        w1.join();  w2.join();
        long parTime = System.currentTimeMillis() - parStart;

        System.out.println("Sequential : ~" + seqTime + " ms");
        System.out.println("Parallel   : ~" + parTime + " ms");
        System.out.println("Speedup    : ~" + (seqTime / Math.max(parTime, 1)) + "x");

        System.out.println("\n=== Lesson 1 Complete ===\n");
    }

    // Thread-safe counter (for shared-heap demo)
    static class SharedCounter {
        private int count = 0;
        public synchronized void increment() { count++; }
        public synchronized int  get()       { return count; }
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
