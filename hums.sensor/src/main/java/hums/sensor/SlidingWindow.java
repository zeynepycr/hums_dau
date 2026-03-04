package hums.sensor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.OptionalDouble;
import java.util.stream.Stream;

/**
 * Bounded sliding-window buffer that holds the last {@code capacity} admissible
 * {@link SensorSample} objects.
 *
 * <p>The implementation uses an {@link ArrayDeque} as an O(1) circular buffer.
 * Pre-allocating the deque with the target capacity avoids any heap growth after
 * the first {@code capacity} insertions, satisfying the deterministic memory
 * requirement of DO-178C environments.</p>
 *
 * <p>This class is <strong>not</strong> thread-safe; the real-time control loop
 * is assumed to call {@code update()} from a single thread.</p>
 */
@RequirementTrace(
    id = {"REQ-HUMS-001"},
    rationale = "Maintains a sliding window of the last N=100 valid sensor samples."
)
public final class SlidingWindow {

    /** Default window size mandated by REQ-HUMS-001. */
    public static final int DEFAULT_CAPACITY = 100;

    private final int capacity;

    // ArrayDeque avoids the null-permitting overhead of LinkedList and is
    // faster than ArrayList for head-removal operations.
    private final Deque<SensorSample> buffer;

    /**
     * Creates a window with the given maximum capacity.
     *
     * @param capacity positive integer; typically {@value #DEFAULT_CAPACITY}
     * @throws IllegalArgumentException if capacity is not positive
     */
    public SlidingWindow(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive, got: " + capacity);
        }
        this.capacity = capacity;
        this.buffer   = new ArrayDeque<>(capacity);
    }

    /** Convenience constructor using the default capacity of 100. */
    public SlidingWindow() {
        this(DEFAULT_CAPACITY);
    }

    /**
     * Adds a sample to the tail of the window.
     * If the window is already full the oldest sample (head) is discarded first.
     *
     * @param sample non-null admissible sample
     * @throws NullPointerException if sample is null
     */
    @RequirementTrace(
        id = {"REQ-HUMS-001"},
        rationale = "Enforces the bounded, fixed-size window by evicting the oldest "
                  + "element when capacity is reached."
    )
    public void add(SensorSample sample) {
        if (sample == null) {
            throw new NullPointerException("sample must not be null");
        }
        if (buffer.size() == capacity) {
            buffer.pollFirst();  // evict oldest – O(1)
        }
        buffer.addLast(sample); // O(1)
    }

    /**
     * Returns a sequential {@link Stream} over a <em>snapshot</em> of the current
     * window contents ordered from oldest to newest.
     *
     * <p>A snapshot (via {@link List#copyOf}) is used so that consumers can apply
     * Stream operations without risk of concurrent modification.</p>
     */
    public Stream<SensorSample> stream() {
        return List.copyOf(buffer).stream();
    }

    /**
     * Computes the arithmetic mean of {@code accelGForce} across all samples
     * currently in the window using the Stream API.
     *
     * @return moving average, or {@link OptionalDouble#empty()} if the window is empty
     */
    @RequirementTrace(
        id = {"REQ-HUMS-001", "REQ-HUMS-009"},
        rationale = "Stream-based moving average for accelGForce as required by 4.2."
    )
    public OptionalDouble accelMovingAverage() {
        return stream()
                .mapToDouble(SensorSample::accelGForce)
                .average();
    }

    /**
     * Computes the arithmetic mean of {@code tachRpm} across all samples
     * currently in the window using the Stream API.
     *
     * @return moving average, or {@link OptionalDouble#empty()} if the window is empty
     */
    @RequirementTrace(
        id = {"REQ-HUMS-001", "REQ-HUMS-009"},
        rationale = "Stream-based moving average for tachRpm as required by 4.2."
    )
    public OptionalDouble tachMovingAverage() {
        return stream()
                .mapToDouble(SensorSample::tachRpm)
                .average();
    }

    /** Returns the number of samples currently held in the window. */
    public int size() {
        return buffer.size();
    }

    /** Returns {@code true} when the window contains no samples. */
    public boolean isEmpty() {
        return buffer.isEmpty();
    }

    /** Returns the maximum number of samples this window can hold. */
    public int capacity() {
        return capacity;
    }
}
