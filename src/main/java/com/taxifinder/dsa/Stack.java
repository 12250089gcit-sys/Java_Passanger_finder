package com.taxifinder.dsa;

/** LIFO stack implemented with a custom dynamic array. */
public class Stack<T> {
    private final DynamicArray<T> values = new DynamicArray<>();
    public int size() { return values.size(); }
    public boolean isEmpty() { return values.isEmpty(); }
    public void push(T value) { values.add(value); }
    public T peek() {
        if (isEmpty()) throw new java.util.NoSuchElementException("Stack is empty");
        return values.get(values.size() - 1);
    }
    public T pop() {
        if (isEmpty()) throw new java.util.NoSuchElementException("Stack is empty");
        return values.removeAt(values.size() - 1);
    }
}
