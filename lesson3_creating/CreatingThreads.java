import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

/**
 * Lesson 3: Creating Threads — All Four Approaches
 *
 * METHOD 1 — Extend Thread class
 * METHOD 2 — Implement Runnable        <- recommended for most cases
 * METHOD 3 — Implement Callable<V>     <- when you need a return value
 * METHOD 4 — Lambda / Anonymous Runnable (Java 8+)
 *
 * Comparison Table:
 * ┌───────────────────┬───────────────┬─────────────────┬───────────────────────┬──────────────────────┐
 * │ Method            │ Returns value?│ Throws checked? │ Can extend another?   │ Best for             │
 * ├───────────────────┼───────────────┼─────────────────┼───────────────────────┼──────────────────────┤
 * │ Extend Thread     │ No            │ No              │ No (single inh.)      │ Simple demos         │
 * │ Implement Runnable│ No            │ No              │ Yes                   │ Most tasks           │
 * │ Implement Callable│ Yes           │ Yes             │ Yes                   │ Tasks needing result │
 * │ Lambda / Anon.    │ No            │ No              │ Yes                   │ Short inline tasks   │
 * └───────────────────┴───────────────┴─────────────────┴───────────────────────┴──────────────────────┘
 */
public class CreatingThreads {

    public static void main(String[] args) throws Exception {

        System.out.println("======================================================");
        System.out.println("  Lesson 3: Creating Threads — All Four Approaches");
        System.out.println("======================================================\n");

        method1_ExtendThread();
        method2_ImplementRunnable();
        method3_ImplementCallable();
        method4_LambdaAndAnonymous();
        printComparisonTable();

        System.out.println("=== Lesson 3 Complete ===\n");
    }

    // ----------------------------------------------------------------
    // METHOD 1: Extend Thread class
    //
    // Subclass Thread and override run().
    // Drawback: Java is single-inheritance. If your class already
    // extends another class, it CANNOT also extend Thread.
    // Also couples task logic to the threading mechanism.
    // ----------------------------------------------------------------
    static void method1_ExtendThread() throws InterruptedException {
        System.out.println("--- Method 1: Extend Thread ---");

        DownloadThread dt = new DownloadThread("report.pdf");
        dt.start();
        dt.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // METHOD 2: Implement Runnable  <- RECOMMENDED
    //
    // Your class can still extend another class.
    // Task (UploadTask) is DECOUPLED from the thread that runs it.
    // The same Runnable can be reused in a thread pool, scheduler, etc.
    // ----------------------------------------------------------------
    static void method2_ImplementRunnable() throws InterruptedException {
        System.out.println("--- Method 2: Implement Runnable (Recommended) ---");

        Runnable task = new UploadTask("data.csv");
        Thread t = new Thread(task, "Uploader-1");
        t.start();
        t.join();
        System.out.println();
    }

    // ----------------------------------------------------------------
    // METHOD 3: Implement Callable<V>
    //
    // Runnable.run() returns void and cannot throw checked exceptions.
    // Callable<V> solves both problems:
    //   call() returns a value of type V
    //   call() can declare checked exceptions
    //
    // Wrap in FutureTask<V> (implements Runnable + Future<V>),
    // pass to Thread, then call futureTask.get() for the result.
    // In production, use ExecutorService.submit(callable) instead.
    // ----------------------------------------------------------------
    static void method3_ImplementCallable() throws Exception {
        System.out.println("--- Method 3: Implement Callable<V> ---");

        Callable<Long> task = new SumCallable(1, 1_000_000);
        FutureTask<Long> future = new FutureTask<>(task);
        Thread t = new Thread(future, "Compute");
        t.start();

        Long result = future.get(); // blocks until done, returns the Long
        System.out.println("Sum = " + result); // 500000500000
        System.out.println();
    }

    // ----------------------------------------------------------------
    // METHOD 4: Lambda / Anonymous Runnable (Java 8+)
    //
    // Since Runnable is a @FunctionalInterface, any lambda IS a Runnable.
    // Most concise form — idiomatic modern Java style for inline tasks.
    // ----------------------------------------------------------------
    static void method4_LambdaAndAnonymous() throws InterruptedException {
        System.out.println("--- Method 4: Lambda & Anonymous Runnable ---");

        // Anonymous inner class (pre-Java-8 style)
        Thread t1 = new Thread(new Runnable() {
            @Override
            public void run() {
                System.out.println("Old style on: " + Thread.currentThread().getName());
            }
        });
        t1.start(); t1.join();

        // Lambda expression (Java 8+) — preferred
        Thread t2 = new Thread(
            () -> System.out.println("Lambda on: " + Thread.currentThread().getName()),
            "LambdaThread"
        );
        t2.start(); t2.join();

        // Method reference (Java 8+)
        Thread t3 = new Thread(CreatingThreads::myStaticMethod, "MethodRefThread");
        t3.start(); t3.join();

        System.out.println();
    }

    static void myStaticMethod() {
        System.out.println("Method ref on: " + Thread.currentThread().getName());
    }

    static void printComparisonTable() {
        System.out.println("--- Comparison Table ---");
        System.out.printf("%-22s %-15s %-17s %-24s %-22s%n",
            "Method / Approach", "Returns value?", "Throws checked?",
            "Can extend another class?", "Best for");
        System.out.println("-".repeat(103));
        System.out.printf("%-22s %-15s %-17s %-24s %-22s%n",
            "Extend Thread",      "No",  "No",  "No",  "Simple demos");
        System.out.printf("%-22s %-15s %-17s %-24s %-22s%n",
            "Implement Runnable", "No",  "No",  "Yes", "Most tasks");
        System.out.printf("%-22s %-15s %-17s %-24s %-22s%n",
            "Implement Callable", "Yes", "Yes", "Yes", "Tasks needing results");
        System.out.printf("%-22s %-15s %-17s %-24s %-22s%n",
            "Lambda / Anonymous", "No",  "No",  "Yes", "Short, inline tasks");
        System.out.println();
    }

    // ----------------------------------------------------------------
    // Supporting classes
    // ----------------------------------------------------------------

    /** Method 1 — extends Thread */
    static class DownloadThread extends Thread {
        private final String fileName;

        DownloadThread(String fileName) {
            super("DownloadThread-" + fileName); // name it!
            this.fileName = fileName;
        }

        @Override
        public void run() {
            System.out.println("[" + getName() + "] Downloading: " + fileName);
            sleep100();
            System.out.println("[" + getName() + "] Done.");
        }

        private void sleep100() {
            try { Thread.sleep(100); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    /** Method 2 — implements Runnable */
    static class UploadTask implements Runnable {
        private final String fileName;

        UploadTask(String fileName) { this.fileName = fileName; }

        @Override
        public void run() {
            System.out.println("[UploadTask] Uploading: " + fileName
                + " on " + Thread.currentThread().getName());
            try { Thread.sleep(100); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            System.out.println("[UploadTask] Done.");
        }
    }

    /** Method 3 — implements Callable<Long> */
    static class SumCallable implements Callable<Long> {
        private final long from, to;

        SumCallable(long from, long to) { this.from = from; this.to = to; }

        @Override
        public Long call() throws Exception {
            System.out.println("[SumCallable | " + Thread.currentThread().getName()
                + "] Computing sum " + from + " .. " + to);
            long sum = 0;
            for (long i = from; i <= to; i++) sum += i;
            return sum;
        }
    }
}
