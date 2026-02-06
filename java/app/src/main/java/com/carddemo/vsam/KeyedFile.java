package com.carddemo.vsam;

import java.io.Closeable;
import java.util.Optional;

public interface KeyedFile<K, V> extends Closeable {
    Optional<V> get(K key);
    void put(K key, V value);
    void update(K key, V value);
}
