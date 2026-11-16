package com.taxifinder.dsa;

/** Hash table using separate chaining with the custom LinkedList. */
public class HashTable<K, V> {
    private static final class Entry<K, V> {
        final K key; V value;
        Entry(K key, V value) { this.key = key; this.value = value; }
    }

    private LinkedList<Entry<K, V>>[] buckets;
    private int size;
    private static final double LOAD_FACTOR = 0.75;

    @SuppressWarnings("unchecked")
    public HashTable() {
        buckets = (LinkedList<Entry<K, V>>[]) new LinkedList[16];
        for (int i = 0; i < buckets.length; i++) buckets[i] = new LinkedList<>();
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public void put(K key, V value) {
        if (key == null) throw new IllegalArgumentException("Null keys are not supported");
        int index = bucketIndex(key, buckets.length);
        for (int i = 0; i < buckets[index].size(); i++) {
            Entry<K, V> entry = buckets[index].get(i);
            if (entry.key.equals(key)) { entry.value = value; return; }
        }
        buckets[index].addLast(new Entry<>(key, value));
        size++;
        if ((double) size / buckets.length > LOAD_FACTOR) resize();
    }

    public V get(K key) {
        if (key == null) return null;
        LinkedList<Entry<K, V>> bucket = buckets[bucketIndex(key, buckets.length)];
        for (int i = 0; i < bucket.size(); i++) {
            Entry<K, V> entry = bucket.get(i);
            if (entry.key.equals(key)) return entry.value;
        }
        return null;
    }

    public boolean containsKey(K key) {
        if (key == null) return false;
        LinkedList<Entry<K, V>> bucket = buckets[bucketIndex(key, buckets.length)];
        for (int i = 0; i < bucket.size(); i++) if (bucket.get(i).key.equals(key)) return true;
        return false;
    }

    public V remove(K key) {
        if (key == null) return null;
        LinkedList<Entry<K, V>> bucket = buckets[bucketIndex(key, buckets.length)];
        for (int i = 0; i < bucket.size(); i++) {
            Entry<K, V> entry = bucket.get(i);
            if (entry.key.equals(key)) { bucket.removeAt(i); size--; return entry.value; }
        }
        return null;
    }

    public void forEach(BiConsumer<K, V> action) {
        for (LinkedList<Entry<K, V>> bucket : buckets) {
            bucket.forEachValue(entry -> action.accept(entry.key, entry.value));
        }
    }

    @FunctionalInterface
    public interface BiConsumer<K, V> { void accept(K key, V value); }

    private int bucketIndex(K key, int length) {
        return (key.hashCode() & 0x7fffffff) % length;
    }

    @SuppressWarnings("unchecked")
    private void resize() {
        LinkedList<Entry<K, V>>[] old = buckets;
        buckets = (LinkedList<Entry<K, V>>[]) new LinkedList[old.length * 2];
        for (int i = 0; i < buckets.length; i++) buckets[i] = new LinkedList<>();
        size = 0;
        for (LinkedList<Entry<K, V>> bucket : old) {
            bucket.forEachValue(entry -> put(entry.key, entry.value));
        }
    }
}
