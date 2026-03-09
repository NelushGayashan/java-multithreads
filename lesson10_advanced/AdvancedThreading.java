import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Lesson 10: Inter-Thread Communication, Deadlock & Shutdown Hooks
 *
 * Topics:
 *   1. wait() / notify() / notifyAll() — Producer-Consumer pattern
 *   2. Deadlock — cause, detection, prevention
 *   3. tryLock() backoff — alternative to lock-ordering
 *   4. Shutdown Hooks — cleanup on JVM exit
 *
 * KEY RULES:
 *   wait(), notify(), notifyAll() MUST be called from inside a
 *   synchronized block on the same object.
 *
 *   ALWAYS use while (not if) before wait() — guards against spurious wakeups.
 *   A thread can wake from wait() without being explicitly notified
 *   (OS-level signal). Re-checking the condition with while ensures
 *   correctness regardless of wakeup reason.
 *
 *   notify()    — wakes ONE arbitrary waiting thread (unpredictable).
 *   notifyAll() — wakes ALL waiting threads; each re-checks its condition.
 *   When in doubt, use notifyAll() — it's safer.
 *
 *   DEADLOCK PREVENTION RULE:
 *   Always acquire multiple locks in the SAME consistent order
 *   across all threads.
 */
public class AdvancedThreading {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 10: Inter-Thread Communication, Deadlock");
        System.out.println("             & Shutdown Hooks");
        System.out.println("======================================================\n");

        demoProducerConsumer();
        demoDeadlockAndFix();
        demoTryLockBackoff();
        demoShutdownHooks();

        System.out.println("=== Lesson 10 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // 1. PRODUCER-CONSUMER with wait() / notifyAll()
    //
    // Producer adds items to a bounded buffer.
    // Consumer takes items from the buffer.
    //
    //   If the buffer is FULL   → producer calls wait()  (releases lock)
    //   If the buffer is EMPTY  → consumer calls wait()  (releases lock)
    //
    // notifyAll() wakes all waiting threads after each put/take.
    //
    // BoundedBuffer.put()  and  BoundedBuffer.take()  are both
    // synchronized on 'this', so wait() / notifyAll() are valid.
    // ----------------------------------------------------------------
    static void demoProducerConsumer() throws InterruptedException {
        System.out.println("--- 1. Producer-Consumer (wait / notifyAll) ---");

        BoundedBuffer<Integer> buffer = new BoundedBuffer<>(3);

        Thread producer = new Thread(() -> {
            for (int i = 1; i <= 8; i++) {
                try {
                    buffer.put(i);
                    System.out.println("  [Producer] put  " + i
                            + "  (buffer size: " + buffer.size() + ")");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                simulateWork(30);
            }
        }, "Producer");

        Thread consumer = new Thread(() -> {
            for (int i = 0; i < 8; i++) {
                try {
                    int item = buffer.take();
                    System.out.println("  [Consumer] took " + item
                            + "  (buffer size: " + buffer.size() + ")");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                simulateWork(60);
            }
        }, "Consumer");

        producer.start(); consumer.start();
        producer.join();  consumer.join();
        System.out.println("  Producer-Consumer finished cleanly.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 2. DEADLOCK — cause and fix
    //
    // Deadlock: two threads each hold a lock and wait for the other's lock.
    //
    //   Thread-A: holds lockX, waiting for lockY
    //   Thread-B: holds lockY, waiting for lockX
    //   → Neither ever proceeds.
    //
    // The BROKEN version (commented out) acquires locks in opposite order.
    // The FIXED version acquires lockA THEN lockB in BOTH threads.
    //
    // Detection: jstack <pid>  or  VisualVM — Java labels deadlocks
    //            explicitly: "Found one Java-level deadlock."
    // ----------------------------------------------------------------
    static void demoDeadlockAndFix() throws InterruptedException {
        System.out.println("--- 2. Deadlock Prevention (consistent lock ordering) ---");

        final Object lockA = new Object();
        final Object lockB = new Object();

        // BROKEN (would deadlock) — shown as comments:
        // Thread-1: synchronized(lockA) { synchronized(lockB) { } }
        // Thread-2: synchronized(lockB) { synchronized(lockA) { } }
        //            ^^^ opposite order → cycle → deadlock

        // FIXED: BOTH threads acquire lockA before lockB
        Thread t1 = new Thread(() -> {
            synchronized (lockA) {
                System.out.println("  [Thread-1] acquired lockA");
                simulateWork(30);
                synchronized (lockB) { // same order as Thread-2
                    System.out.println("  [Thread-1] acquired lockB — doing work.");
                }
            }
        }, "Thread-1");

        Thread t2 = new Thread(() -> {
            synchronized (lockA) { // same order as Thread-1
                System.out.println("  [Thread-2] acquired lockA");
                simulateWork(30);
                synchronized (lockB) {
                    System.out.println("  [Thread-2] acquired lockB — doing work.");
                }
            }
        }, "Thread-2");

        t1.start(); t2.start();
        t1.join();  t2.join();
        System.out.println("  Both threads completed — no deadlock!");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 3. tryLock() BACKOFF — alternative deadlock prevention
    //
    // If a thread cannot acquire BOTH locks, it releases ALL held locks
    // and retries later. This breaks the hold-and-wait condition
    // that causes deadlock.
    // ----------------------------------------------------------------
    static void demoTryLockBackoff() throws InterruptedException {
        System.out.println("--- 3. tryLock() Backoff Pattern ---");

        ReentrantLock lockA = new ReentrantLock();
        ReentrantLock lockB = new ReentrantLock();

        Thread worker = new Thread(() -> {
            int attempts = 0;
            while (true) {
                boolean gotA = false, gotB = false;
                try {
                    gotA = lockA.tryLock();
                    if (gotA) {
                        gotB = lockB.tryLock();
                        if (gotB) {
                            System.out.println("  [TryLockWorker] got both locks"
                                    + " on attempt " + (++attempts) + " — doing work.");
                            simulateWork(30);
                            return; // success
                        }
                    }
                } finally {
                    if (gotB) lockB.unlock();
                    if (gotA) lockA.unlock();
                }
                // Back off and retry
                attempts++;
                simulateWork(10);
            }
        }, "TryLockWorker");

        worker.start();
        worker.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 4. SHUTDOWN HOOKS
    //
    // A shutdown hook is a Thread registered with the JVM that runs
    // when the JVM begins shutting down:
    //   - System.exit()
    //   - Last non-daemon thread finishes
    //   - Ctrl+C / SIGTERM signal
    //
    // Multiple hooks run CONCURRENTLY; order is NOT guaranteed.
    //
    // DO:
    //   Close file handles, flush log buffers, release locks,
    //   gracefully stop background threads.
    //
    // DO NOT:
    //   Call System.exit() inside a hook (recursive shutdown).
    //   Perform long-running operations (limited time).
    //   Rely on ordering between hooks.
    // ----------------------------------------------------------------
    static void demoShutdownHooks() throws InterruptedException {
        System.out.println("--- 4. Shutdown Hooks ---");

        // Register a cleanup hook
        Thread cleanupHook = new Thread(() -> {
            System.out.println("  [ShutdownHook] JVM is shutting down...");
            System.out.println("  [ShutdownHook] Flushing logs...");
            System.out.println("  [ShutdownHook] Closing connections...");
            System.out.println("  [ShutdownHook] Cleanup complete.");
        }, "CleanupHook");

        Runtime.getRuntime().addShutdownHook(cleanupHook);
        System.out.println("  Shutdown hook registered.");

        // Register a second hook (runs concurrently with the first)
        Runtime.getRuntime().addShutdownHook(new Thread(() ->
            System.out.println("  [Hook-2] Another concurrent hook running."),
            "Hook-2"
        ));

        // Demonstrate removing a hook
        Thread removableHook = new Thread(
            () -> System.out.println("  [RemovableHook] This should NOT print."),
            "RemovableHook"
        );
        Runtime.getRuntime().addShutdownHook(removableHook);
        Runtime.getRuntime().removeShutdownHook(removableHook); // removed before JVM exit
        System.out.println("  RemovableHook added then removed — will not run.");

        System.out.println("  (Hooks will fire when the JVM exits at the end of main.)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // BoundedBuffer — classic Producer-Consumer buffer
    // ----------------------------------------------------------------
    static class BoundedBuffer<T> {
        private final Queue<T> queue    = new LinkedList<>();
        private final int      capacity;

        BoundedBuffer(int cap) { this.capacity = cap; }

        synchronized void put(T item) throws InterruptedException {
            while (queue.size() == capacity) {
                wait(); // release lock, enter WAITING — re-acquires on wakeup
            }
            queue.add(item);
            notifyAll(); // wake all waiting consumers
        }

        synchronized T take() throws InterruptedException {
            while (queue.isEmpty()) {
                wait(); // release lock, enter WAITING — re-acquires on wakeup
            }
            T item = queue.poll();
            notifyAll(); // wake all waiting producers
            return item;
        }

        synchronized int size() { return queue.size(); }
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
