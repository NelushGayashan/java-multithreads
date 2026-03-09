/**
 * Lesson 2: The Thread Life Cycle — Six States Explained
 *
 * Every Java thread is always in exactly one of six states
 * defined in the Thread.State enum:
 *
 *   NEW  ──── start() ────►  RUNNABLE  ◄──── scheduled ────► (executing)
 *                                │                                   │
 *                                │◄──── time expires / notified ─────┤
 *                                │                                   ▼
 *                           BLOCKED ◄──── waiting for lock ── (releases lock)
 *                                │
 *                           WAITING ◄──── wait(), join() (indefinite)
 *                                │
 *                       TIMED_WAITING ◄── sleep(n), wait(n), join(n)
 *                                │
 *                          TERMINATED ◄── run() returned or threw exception
 *
 * State Transition Table:
 * ┌────────────────┬───────────────────────────────────────┬─────────────────┐
 * │ From           │ Trigger                               │ To              │
 * ├────────────────┼───────────────────────────────────────┼─────────────────┤
 * │ NEW            │ start()                               │ RUNNABLE        │
 * │ RUNNABLE       │ sleep(n) / wait(n) / join(n)          │ TIMED_WAITING   │
 * │ RUNNABLE       │ wait() / join()                       │ WAITING         │
 * │ RUNNABLE       │ Attempt to enter locked synchronized  │ BLOCKED         │
 * │ RUNNABLE       │ run() method finishes                 │ TERMINATED      │
 * │ TIMED_WAITING  │ Timeout expires or notified           │ RUNNABLE        │
 * │ WAITING        │ notify() / notifyAll() / joined ends  │ RUNNABLE        │
 * │ BLOCKED        │ Lock becomes available                │ RUNNABLE        │
 * └────────────────┴───────────────────────────────────────┴─────────────────┘
 */
public class ThreadLifeCycle {

    private static final Object LOCK = new Object();

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 2: The Thread Life Cycle — Six States");
        System.out.println("======================================================\n");

        demoNew();
        demoRunnableAndTimedWaiting();
        demoTerminated();
        demoBlocked();
        demoWaiting();
        demoFullTrace();

        System.out.println("=== Lesson 2 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // STATE 1: NEW
    // Thread object exists; start() has NOT been called yet.
    // No OS thread has been allocated.
    // ----------------------------------------------------------------
    static void demoNew() {
        System.out.println("--- STATE: NEW ---");
        Thread t = new Thread(() -> System.out.println("Hello from thread"));
        System.out.println("After 'new Thread(...)' -> State: " + t.getState()); // NEW
        System.out.println();
    }

    // ----------------------------------------------------------------
    // STATE 2: RUNNABLE
    // After start(), the JVM requests an OS thread.
    // "ready" and "running" are both RUNNABLE in Java.
    //
    // STATE 4: TIMED_WAITING
    // Thread is sleeping with a timeout — wakes automatically on expiry.
    // ----------------------------------------------------------------
    static void demoRunnableAndTimedWaiting() throws InterruptedException {
        System.out.println("--- STATE: RUNNABLE & TIMED_WAITING ---");

        Thread t = new Thread(() -> {
            try { Thread.sleep(400); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "SleepingThread");

        System.out.println("Before start()  -> " + t.getState()); // NEW
        t.start();
        System.out.println("After  start()  -> " + t.getState()); // RUNNABLE
        Thread.sleep(50);
        System.out.println("During sleep()  -> " + t.getState()); // TIMED_WAITING
        t.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // STATE 6: TERMINATED
    // run() returned normally (or threw an uncaught exception).
    // Calling start() again throws IllegalThreadStateException.
    // ----------------------------------------------------------------
    static void demoTerminated() throws InterruptedException {
        System.out.println("--- STATE: TERMINATED ---");

        Thread t = new Thread(() -> System.out.println("  Task done."), "ShortTask");
        t.start();
        t.join();

        System.out.println("After join()    -> " + t.getState()); // TERMINATED

        try {
            t.start(); // THROWS
        } catch (IllegalThreadStateException e) {
            System.out.println("Caught IllegalThreadStateException"
                    + " — cannot restart a terminated thread!");
        }
        System.out.println();
    }

    // ----------------------------------------------------------------
    // STATE 3: BLOCKED
    // Thread tries to enter a synchronized block, but another thread
    // holds the monitor. It waits — not consuming CPU — in BLOCKED.
    // ----------------------------------------------------------------
    static void demoBlocked() throws InterruptedException {
        System.out.println("--- STATE: BLOCKED ---");

        Thread holder = new Thread(() -> {
            synchronized (LOCK) {
                System.out.println("  [LockHolder] acquired lock, sleeping 300 ms...");
                try { Thread.sleep(300); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                System.out.println("  [LockHolder] releasing lock.");
            }
        }, "LockHolder");

        Thread blocker = new Thread(() -> {
            System.out.println("  [Blocker] trying to acquire lock...");
            synchronized (LOCK) { // BLOCKED until LockHolder releases
                System.out.println("  [Blocker] got the lock!");
            }
        }, "Blocker");

        holder.start();
        Thread.sleep(30);  // ensure LockHolder grabs lock first
        blocker.start();
        Thread.sleep(30);  // give Blocker time to hit synchronized

        System.out.println("Blocker state   -> " + blocker.getState()); // BLOCKED

        holder.join(); blocker.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // STATE 5: WAITING
    // Thread is indefinitely suspended until another thread signals it.
    //   notify() / notifyAll()  (after Object.wait())
    //   or the joined thread terminates (after Thread.join())
    // ----------------------------------------------------------------
    static void demoWaiting() throws InterruptedException {
        System.out.println("--- STATE: WAITING ---");

        Thread longTask = new Thread(() -> {
            try { Thread.sleep(500); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "LongTask");

        Thread waiter = new Thread(() -> {
            try {
                System.out.println("  [Waiter] calling longTask.join() ...");
                longTask.join(); // indefinite join → WAITING
                System.out.println("  [Waiter] resumed after LongTask finished.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Waiter");

        longTask.start();
        waiter.start();
        Thread.sleep(60); // let Waiter enter join()

        System.out.println("Waiter state    -> " + waiter.getState()); // WAITING

        longTask.join(); waiter.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // FULL TRACE — watch all transitions printed one after the other
    // ----------------------------------------------------------------
    static void demoFullTrace() throws InterruptedException {
        System.out.println("--- FULL LIFECYCLE TRACE ---");

        Thread traced = new Thread(() -> {
            System.out.println("  [Traced] Inside run()  -> "
                    + Thread.currentThread().getState()); // RUNNABLE
            try { Thread.sleep(200); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            System.out.println("  [Traced] After sleep() -> "
                    + Thread.currentThread().getState()); // RUNNABLE
        }, "TracedThread");

        System.out.println("Before start()  -> " + traced.getState()); // NEW
        traced.start();
        System.out.println("After  start()  -> " + traced.getState()); // RUNNABLE
        Thread.sleep(50);
        System.out.println("During sleep()  -> " + traced.getState()); // TIMED_WAITING
        traced.join();
        System.out.println("After  join()   -> " + traced.getState()); // TERMINATED
        System.out.println();
    }
}
