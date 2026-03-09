# Java Multithreading — Complete Project
### Based on: "Java Multithreading: The Complete Deep-Dive Guide" by Nelush Gayashan Fernando

---

## Project Structure

```
java-multithreading/
├── lesson1_basics/
│   └── MultithreadingBasics.java    — shared heap, race conditions, sleep(), yield()
├── lesson2_lifecycle/
│   └── ThreadLifeCycle.java         — all 6 Thread.State transitions with live output
├── lesson3_creating/
│   └── CreatingThreads.java         — extend Thread, Runnable, Callable, Lambda
├── lesson4_starting/
│   └── StartingThreads.java         — start() vs run(), double-start, isAlive()
├── lesson5_joining/
│   └── JoiningThreads.java          — all 3 join() overloads, aggregate, pipeline
├── lesson6_naming_priority/
│   └── NamingAndPriority.java       — 3 naming ways, ThreadFactory, priority demo
├── lesson7_daemon_groups/
│   └── DaemonAndThreadGroup.java    — daemon lifecycle, ThreadGroup bulk ops
├── lesson8_pools/
│   └── ThreadPools.java             — all 5 Executors types, Future, shutdown
├── lesson9_synchronization/
│   └── Synchronization.java         — race → synchronized → Lock → volatile → Atomic
└── lesson10_advanced/
    └── AdvancedThreading.java        — wait/notifyAll, deadlock fix, tryLock, hooks
```

---

## How to Compile & Run

Each file is **self-contained** — compile and run independently:

```bash
# Compile
javac lesson1_basics/MultithreadingBasics.java

# Run
java -cp lesson1_basics MultithreadingBasics
```

Or compile all at once:
```bash
find . -name "*.java" -exec javac {} \;
```

---

## Key Concepts Per Lesson

| Lesson | File | Key Concepts |
|--------|------|-------------|
| 1 | MultithreadingBasics | Process vs thread, shared heap, race condition, sleep(), yield() |
| 2 | ThreadLifeCycle | NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING, TERMINATED |
| 3 | CreatingThreads | Extend Thread, Runnable, Callable+FutureTask, Lambda |
| 4 | StartingThreads | start() vs run(), IllegalThreadStateException, isAlive() |
| 5 | JoiningThreads | join() overloads, aggregate results, pipeline, InterruptedException |
| 6 | NamingAndPriority | 3 naming methods, ThreadFactory, priority hints |
| 7 | DaemonAndThreadGroup | Daemon rules, child inheritance, group.interrupt() |
| 8 | ThreadPools | Fixed, Cached, Single, Scheduled, WorkStealing, Future |
| 9 | Synchronization | synchronized, ReentrantLock, ReadWriteLock, volatile, Atomic |
| 10 | AdvancedThreading | wait/notifyAll, deadlock prevention, tryLock backoff, shutdown hooks |

---

## Golden Rules

| Topic | Rule |
|-------|------|
| Thread creation | Prefer Runnable/Callable; use Executor for pools |
| start() | Always call start(), never run() directly |
| join() | Use join() whenever you need to read thread results |
| Naming | Always name your threads — debug lives depend on it |
| Daemon | Mark background helper threads as daemon |
| Synchronization | Lock the minimum scope; always unlock in finally |
| Deadlock | Always acquire locks in consistent order |
| volatile | Only for visibility, not for compound operations |
| Atomics | Prefer AtomicXxx over synchronized for single variables |
| Thread pools | Prefer ExecutorService over raw Thread for production |

---

*Happy threading. May your locks always be released and your races never be won.*
