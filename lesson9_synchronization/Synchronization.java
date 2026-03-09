import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Lesson 9: Synchronization — Preventing Race Conditions
 *
 * THE PROBLEM: A race condition occurs when the outcome depends on
 * the non-deterministic interleaving of thread operations on shared state.
 *
 *   count++;  // looks like one operation but is actually three:
 *             //   (1) read count
 *             //   (2) add 1
 *             //   (3) write count back
 *   Between steps 1 and 3, another thread can read the same stale
 *   value and produce an incorrect result. This is a read-modify-write race.
 *
 * Tools covered:
 *   1. synchronized method
 *   2. synchronized block (fine-grained locking)
 *   3. static synchronized
 *   4. ReentrantLock — explicit, flexible
 *   5. ReadWriteLock — multiple readers, one writer
 *   6. volatile       — visibility without atomicity
 *   7. AtomicInteger / AtomicLong — lock-free, CAS-based
 *
 * Summary Table:
 * ┌──────────────────────┬─────────────┬───────────┬───────────────┬─────────────┬────────────────────────┐
 * │ Tool                 │ Scope       │ Reentrant?│ Interruptible?│ tryLock?    │ Best for               │
 * ├──────────────────────┼─────────────┼───────────┼───────────────┼─────────────┼────────────────────────┤
 * │ synchronized method  │ this        │ Yes       │ No            │ No          │ Simple mutual exclusion│
 * │ synchronized block   │ Any object  │ Yes       │ No            │ No          │ Fine-grained locking   │
 * │ ReentrantLock        │ Any         │ Yes       │ Yes           │ Yes         │ Complex scenarios      │
 * │ ReadWriteLock        │ Any         │ Yes       │ Yes           │ Yes         │ Read-heavy caches      │
 * │ volatile             │ Variable    │ N/A       │ N/A           │ N/A         │ Visibility flags       │
 * │ AtomicXxx            │ Variable    │ N/A       │ N/A           │ N/A         │ Single-variable counter│
 * └──────────────────────┴─────────────┴───────────┴───────────────┴─────────────┴────────────────────────┘
 */
public class Synchronization {

    public static void main(String[] args) throws InterruptedException {

        System.out.println("======================================================");
        System.out.println("  Lesson 9: Synchronization — Preventing Race Conditions");
        System.out.println("======================================================\n");

        demoRaceCondition();
        demoSynchronizedMethod();
        demoSynchronizedBlock();
        demoStaticSynchronized();
        demoReentrantLock();
        demoReadWriteLock();
        demoVolatile();
        demoAtomicClasses();
        printSummaryTable();

        System.out.println("=== Lesson 9 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // 1. RACE CONDITION — the problem we are solving
    // ----------------------------------------------------------------
    static void demoRaceCondition() throws InterruptedException {
        System.out.println("--- 1. Race Condition (unsynchronised) ---");

        UnsafeCounter unsafe = new UnsafeCounter();
        Thread[] threads = new Thread[5];

        for (int i = 0; i < 5; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) unsafe.increment();
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join();

        System.out.println("  Expected : 5000");
        System.out.println("  Actual   : " + unsafe.count
                + "  <- lost increments due to race condition!");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 2. synchronized METHOD
    //
    // Acquires the object's intrinsic lock before executing.
    // Only one thread can be inside ANY synchronized method of the
    // same object at a time.
    //
    // IMPORTANT: synchronize ALL methods that access shared state —
    // if you synchronize withdraw() but not getBalance(), another
    // thread can read a half-updated value.
    // ----------------------------------------------------------------
    static void demoSynchronizedMethod() throws InterruptedException {
        System.out.println("--- 2. synchronized Method ---");

        BankAccount account = new BankAccount(1000);
        Thread[] withdrawers = new Thread[5];

        for (int i = 0; i < 5; i++) {
            withdrawers[i] = new Thread(() -> account.withdraw(100));
            withdrawers[i].start();
        }
        for (Thread t : withdrawers) t.join();

        System.out.println("  Starting balance : 1000");
        System.out.println("  After 5x withdraw(100): " + account.getBalance()
                + "  (expected: 500)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 3. synchronized BLOCK — fine-grained locking
    //
    // Locks only the critical section, allowing unprotected code
    // to run concurrently → better performance.
    //
    // Use a dedicated private Object as the lock (not 'this') to
    // prevent external code from acquiring the same monitor.
    // ----------------------------------------------------------------
    static void demoSynchronizedBlock() throws InterruptedException {
        System.out.println("--- 3. synchronized Block (fine-grained) ---");

        FineGrainedCounter fgc = new FineGrainedCounter();
        Thread[] threads = new Thread[5];

        for (int i = 0; i < 5; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) fgc.process("item");
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join();

        System.out.println("  Count = " + fgc.getCount() + "  (expected: 5000)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 4. static synchronized
    //
    // Locks on the Class object (shared across ALL instances).
    // ----------------------------------------------------------------
    static void demoStaticSynchronized() throws InterruptedException {
        System.out.println("--- 4. static synchronized ---");

        Thread[] threads = new Thread[5];
        for (int i = 0; i < 5; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) IdGenerator.nextId();
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join();

        System.out.println("  IdGenerator.nextId() called 5000 times.");
        System.out.println("  Last ID = " + IdGenerator.getCounter()
                + "  (expected: 5000)");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 5. ReentrantLock — explicit, flexible locking
    //
    // Advantages over synchronized:
    //   tryLock()              — non-blocking attempt
    //   tryLock(time, unit)    — try for a limited time
    //   lockInterruptibly()    — interruptible wait
    //   newCondition()         — multiple wait/signal queues
    //   new ReentrantLock(true)— fairness mode (FIFO)
    //
    // CRITICAL RULE: always call unlock() in a finally block.
    // If count++ throws without finally, the lock leaks forever.
    // ----------------------------------------------------------------
    static void demoReentrantLock() throws InterruptedException {
        System.out.println("--- 5. ReentrantLock ---");

        ReentrantCounter rc = new ReentrantCounter();
        Thread[] threads = new Thread[5];

        for (int i = 0; i < 5; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) rc.safeIncrement();
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join();

        System.out.println("  Count = " + rc.getCount() + "  (expected: 5000)");

        // Non-blocking tryLock() demo
        Lock lock = new ReentrantLock();
        if (lock.tryLock()) {
            try {
                System.out.println("  tryLock() acquired — doing work.");
            } finally {
                lock.unlock();
            }
        } else {
            System.out.println("  Lock busy — doing something else.");
        }
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 6. ReadWriteLock — multiple readers, one writer
    //
    // When reads >> writes, plain ReentrantLock over-serialises.
    // ReadWriteLock allows concurrent reads while ensuring
    // exclusive writes.
    // ----------------------------------------------------------------
    static void demoReadWriteLock() throws InterruptedException {
        System.out.println("--- 6. ReadWriteLock (read-heavy cache) ---");

        RWCache cache = new RWCache();
        cache.put("greeting", "hello");
        cache.put("language", "Java");

        Thread writer = new Thread(() -> {
            for (int i = 0; i < 3; i++) {
                cache.put("key-" + i, "value-" + i);
                System.out.println("  [Writer] put key-" + i);
                simulateWork(60);
            }
        }, "Writer");

        Thread[] readers = new Thread[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            readers[idx] = new Thread(() -> {
                for (int j = 0; j < 4; j++) {
                    String v = cache.get("greeting");
                    System.out.println("  [Reader-" + idx + "] greeting = " + v);
                    simulateWork(30);
                }
            }, "Reader-" + i);
        }

        writer.start();
        for (Thread r : readers) r.start();
        writer.join();
        for (Thread r : readers) r.join();

        System.out.println("  Multiple readers ran concurrently; writer was exclusive.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 7. volatile — visibility without atomicity
    //
    // Guarantees a write is immediately flushed to main memory and
    // visible to all threads. Without volatile, the JVM/CPU may
    // cache values in registers, causing stale reads.
    //
    // volatile does NOT provide atomicity:
    //   volatile int counter; counter++; is still a race condition.
    //
    // Use for:
    //   - Simple boolean flags written by one thread, read by others
    //   - Variables needing visibility but not compound operations
    // ----------------------------------------------------------------
    static void demoVolatile() throws InterruptedException {
        System.out.println("--- 7. volatile flag ---");

        VolatileRunner vr = new VolatileRunner();
        Thread worker = new Thread(vr::run, "VolatileWorker");
        worker.start();

        Thread.sleep(200);
        System.out.println("  [Main] setting stop = true (visible immediately)");
        vr.stop = true; // immediately visible to VolatileWorker

        worker.join();
        System.out.println("  Worker stopped cleanly via volatile flag.");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // 8. Atomic classes — lock-free concurrency via CAS
    //
    // Use Compare-And-Swap (CAS) CPU instructions — hardware-level
    // atomic operations with no lock overhead.
    //
    //   AtomicInteger, AtomicLong, AtomicBoolean
    //   AtomicReference<V>  — atomic reference update
    //   LongAdder           — better under high contention (Java 8+)
    // ----------------------------------------------------------------
    static void demoAtomicClasses() throws InterruptedException {
        System.out.println("--- 8. Atomic Classes (lock-free CAS) ---");

        AtomicInteger atomicCount = new AtomicInteger(0);
        AtomicLong    atomicSum   = new AtomicLong(0);

        Thread[] threads = new Thread[5];
        for (int i = 0; i < 5; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) {
                    atomicCount.incrementAndGet();      // atomic count++
                    atomicSum.addAndGet(1);             // atomic sum += 1
                }
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join();

        System.out.println("  atomicCount = " + atomicCount.get()
                + "  (expected: 5000)");
        System.out.println("  atomicSum   = " + atomicSum.get()
                + "  (expected: 5000)");

        // compareAndSet — CAS operation: if current == expected, set to update
        boolean swapped = atomicCount.compareAndSet(5000, 0);
        System.out.println("  compareAndSet(5000, 0) = " + swapped
                + "  -> count is now " + atomicCount.get());
        System.out.println();
    }

    static void printSummaryTable() {
        System.out.println("--- Synchronization Summary Table ---");
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "Tool", "Scope", "Reentrant?", "Interruptible?", "tryLock?", "Best for");
        System.out.println("-".repeat(100));
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "synchronized method",  "this",       "Yes", "No",  "No",  "Simple mutual exclusion");
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "synchronized block",   "Any object", "Yes", "No",  "No",  "Fine-grained locking");
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "ReentrantLock",        "Any",        "Yes", "Yes", "Yes", "Complex scenarios");
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "ReadWriteLock",        "Any",        "Yes", "Yes", "Yes", "Read-heavy caches");
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "volatile",             "Variable",   "N/A", "N/A", "N/A", "Visibility flags");
        System.out.printf("%-22s %-13s %-11s %-15s %-12s %-24s%n",
            "AtomicXxx",            "Variable",   "N/A", "N/A", "N/A", "Single-variable counters");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // Supporting classes
    // ----------------------------------------------------------------

    static class UnsafeCounter {
        int count = 0;
        void increment() { count++; } // NOT thread-safe
    }

    static class BankAccount {
        private int balance;
        BankAccount(int balance) { this.balance = balance; }

        public synchronized void withdraw(int amount) {
            if (balance >= amount) balance -= amount;
        }
        public synchronized int getBalance() { return balance; }
    }

    static class FineGrainedCounter {
        private int count = 0;
        private final Object lock = new Object(); // dedicated lock

        public void process(String input) {
            // Expensive processing runs OUTSIDE the lock
            @SuppressWarnings("unused")
            String processed = input.toUpperCase(); // no lock needed

            synchronized (lock) { // lock only for the critical section
                count++;
            }
            // More work could go here, also without the lock
        }
        public int getCount() { synchronized (lock) { return count; } }
    }

    static class IdGenerator {
        private static long counter = 0;
        public static synchronized long nextId()    { return ++counter; }
        public static synchronized long getCounter(){ return counter;   }
    }

    static class ReentrantCounter {
        private int count = 0;
        private final Lock lock = new ReentrantLock();

        public void safeIncrement() {
            lock.lock();
            try {
                count++;
            } finally {
                lock.unlock(); // ALWAYS in finally to avoid lock leaks!
            }
        }
        public int getCount() { return count; }
    }

    static class RWCache {
        private final ReadWriteLock rwLock = new ReentrantReadWriteLock();
        private final Map<String, String> cache = new HashMap<>();

        public String get(String key) {
            rwLock.readLock().lock(); // multiple threads can hold readLock
            try {
                return cache.get(key);
            } finally {
                rwLock.readLock().unlock();
            }
        }

        public void put(String key, String value) {
            rwLock.writeLock().lock(); // exclusive — no readers or writers
            try {
                cache.put(key, value);
            } finally {
                rwLock.writeLock().unlock();
            }
        }
    }

    static class VolatileRunner {
        volatile boolean stop = false; // write immediately visible to all threads

        public void run() {
            int count = 0;
            while (!stop) { // always reads from main memory
                count++;
            }
            System.out.println("  [VolatileWorker] stopped after " + count + " iterations.");
        }
    }

    static void simulateWork(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
