package com.taxifinder.dsa;

import java.util.NoSuchElementException;
import java.util.function.Consumer;

/** Resizable array implemented without Java collection classes. */
public class DynamicArray<T> {
    private Object[] elements;
    private int size;

    public DynamicArray() { this(8); }

    public DynamicArray(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("Capacity must be positive");
        elements = new Object[capacity];
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public void add(T value) {
        ensureCapacity(size + 1);
        elements[size++] = value;
    }

    public void insert(int index, T value) {
        checkInsertIndex(index);
        ensureCapacity(size + 1);
        for (int i = size; i > index; i--) elements[i] = elements[i - 1];
        elements[index] = value;
        size++;
    }

    @SuppressWarnings("unchecked")
    public T get(int index) {
        checkElementIndex(index);
        return (T) elements[index];
    }

    public T set(int index, T value) {
        checkElementIndex(index);
        @SuppressWarnings("unchecked") T old = (T) elements[index];
        elements[index] = value;
        return old;
    }

    public T removeAt(int index) {
        checkElementIndex(index);
        @SuppressWarnings("unchecked") T removed = (T) elements[index];
        for (int i = index; i < size - 1; i++) elements[i] = elements[i + 1];
        elements[--size] = null;
        return removed;
    }

    public boolean remove(T value) {
        int index = indexOf(value);
        if (index < 0) return false;
        removeAt(index);
        return true;
    }

    public int indexOf(T value) {
        for (int i = 0; i < size; i++) {
            if (value == null ? elements[i] == null : value.equals(elements[i])) return i;
        }
        return -1;
    }

    public void clear() {
        for (int i = 0; i < size; i++) elements[i] = null;
        size = 0;
    }

    public void forEachValue(Consumer<? super T> action) {
        for (int i = 0; i < size; i++) {
            @SuppressWarnings("unchecked") T value = (T) elements[i];
            action.accept(value);
        }
    }

    private void ensureCapacity(int required) {
        if (required <= elements.length) return;
        int newCapacity = Math.max(required, elements.length * 2);
        Object[] expanded = new Object[newCapacity];
        for (int i = 0; i < size; i++) expanded[i] = elements[i];
        elements = expanded;
    }

    private void checkElementIndex(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException("Index: " + index + ", size: " + size);
    }
    private void checkInsertIndex(int index) {
        if (index < 0 || index > size) throw new IndexOutOfBoundsException("Index: " + index + ", size: " + size);
    }
}
