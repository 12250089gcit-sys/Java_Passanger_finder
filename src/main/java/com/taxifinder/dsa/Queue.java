package com.taxifinder.dsa;

/** FIFO queue implemented with a linked chain. */
public class Queue<T> {
    private static final class Node<T> {
        T value; Node<T> next;
        Node(T value) { this.value = value; }
    }
    private Node<T> front, rear;
    private int size;

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public void enqueue(T value) {
        Node<T> node = new Node<>(value);
        if (rear == null) front = rear = node;
        else { rear.next = node; rear = node; }
        size++;
    }

    public T peek() {
        if (front == null) throw new java.util.NoSuchElementException("Queue is empty");
        return front.value;
    }

    public T dequeue() {
        if (front == null) throw new java.util.NoSuchElementException("Queue is empty");
        T value = front.value;
        front = front.next;
        if (front == null) rear = null;
        size--;
        return value;
    }
}
