package com.taxifinder.dsa;

/** Binary max-heap priority queue. Higher comparator result means higher priority. */
public class PriorityQueue<T> {
    @FunctionalInterface public interface Comparator<T> { int compare(T a, T b); }
    private final DynamicArray<T> heap = new DynamicArray<>();
    private final Comparator<T> comparator;

    public PriorityQueue(Comparator<T> comparator) {
        if (comparator == null) throw new IllegalArgumentException("Comparator is required");
        this.comparator = comparator;
    }
    public int size() { return heap.size(); }
    public boolean isEmpty() { return heap.isEmpty(); }

    public void offer(T value) {
        heap.add(value);
        siftUp(heap.size() - 1);
    }
    public T peek() {
        if (isEmpty()) throw new java.util.NoSuchElementException("Priority queue is empty");
        return heap.get(0);
    }
    public T poll() {
        if (isEmpty()) throw new java.util.NoSuchElementException("Priority queue is empty");
        T top = heap.get(0);
        T last = heap.removeAt(heap.size() - 1);
        if (!isEmpty()) { heap.set(0, last); siftDown(0); }
        return top;
    }
    private void siftUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (comparator.compare(heap.get(index), heap.get(parent)) <= 0) break;
            swap(index, parent); index = parent;
        }
    }
    private void siftDown(int index) {
        while (true) {
            int left = index * 2 + 1, right = left + 1, best = index;
            if (left < heap.size() && comparator.compare(heap.get(left), heap.get(best)) > 0) best = left;
            if (right < heap.size() && comparator.compare(heap.get(right), heap.get(best)) > 0) best = right;
            if (best == index) return;
            swap(index, best); index = best;
        }
    }
    private void swap(int a, int b) {
        T temp = heap.get(a); heap.set(a, heap.get(b)); heap.set(b, temp);
    }
}
