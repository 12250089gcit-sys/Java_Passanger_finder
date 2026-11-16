package com.taxifinder.dsa;

import java.util.NoSuchElementException;
import java.util.function.Consumer;

/** Singly linked list implemented from scratch. */
public class LinkedList<T> {
    private static final class Node<T> {
        T value; Node<T> next;
        Node(T value) { this.value = value; }
    }

    private Node<T> head, tail;
    private int size;

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public void addLast(T value) {
        Node<T> node = new Node<>(value);
        if (tail == null) head = tail = node;
        else { tail.next = node; tail = node; }
        size++;
    }

    public void addFirst(T value) {
        Node<T> node = new Node<>(value);
        node.next = head;
        head = node;
        if (tail == null) tail = node;
        size++;
    }

    public T get(int index) {
        checkIndex(index);
        return nodeAt(index).value;
    }

    public boolean contains(T value) { return indexOf(value) >= 0; }

    public int indexOf(T value) {
        Node<T> current = head;
        int i = 0;
        while (current != null) {
            if (value == null ? current.value == null : value.equals(current.value)) return i;
            current = current.next; i++;
        }
        return -1;
    }

    public T removeAt(int index) {
        checkIndex(index);
        Node<T> removed;
        if (index == 0) {
            removed = head; head = head.next;
            if (head == null) tail = null;
        } else {
            Node<T> previous = nodeAt(index - 1);
            removed = previous.next;
            previous.next = removed.next;
            if (removed == tail) tail = previous;
        }
        size--;
        return removed.value;
    }

    public boolean remove(T value) {
        int index = indexOf(value);
        if (index < 0) return false;
        removeAt(index);
        return true;
    }

    public void forEachValue(Consumer<? super T> action) {
        Node<T> current = head;
        while (current != null) { action.accept(current.value); current = current.next; }
    }

    private Node<T> nodeAt(int index) {
        Node<T> current = head;
        for (int i = 0; i < index; i++) current = current.next;
        return current;
    }
    private void checkIndex(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException("Index: " + index + ", size: " + size);
    }
}
