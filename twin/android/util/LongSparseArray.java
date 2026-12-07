package android.util;

import java.util.Map;
import java.util.TreeMap;

/** Android's map from numbers to things, working: the FTC SDK keeps its threads in one. */
public class LongSparseArray<E> implements Cloneable {
    private final TreeMap<Long, E> map = new TreeMap<>();

    public LongSparseArray() {}

    public LongSparseArray(int capacity) {}

    public E get(long key) {
        return map.get(key);
    }

    public E get(long key, E otherwise) {
        return map.getOrDefault(key, otherwise);
    }

    public void put(long key, E value) {
        map.put(key, value);
    }

    public void append(long key, E value) {
        map.put(key, value);
    }

    public void delete(long key) {
        map.remove(key);
    }

    public void remove(long key) {
        map.remove(key);
    }

    public int size() {
        return map.size();
    }

    public long keyAt(int index) {
        return entryAt(index).getKey();
    }

    public E valueAt(int index) {
        return entryAt(index).getValue();
    }

    public int indexOfKey(long key) {
        return map.containsKey(key) ? map.headMap(key).size() : ~map.headMap(key).size();
    }

    public void clear() {
        map.clear();
    }

    private Map.Entry<Long, E> entryAt(int index) {
        for (Map.Entry<Long, E> entry : map.entrySet()) if (index-- == 0) return entry;
        throw new ArrayIndexOutOfBoundsException();
    }
}
