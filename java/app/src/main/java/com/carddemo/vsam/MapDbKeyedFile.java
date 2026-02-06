package com.carddemo.vsam;

import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.HTreeMap;
import org.mapdb.Serializer;

import java.io.File;
import java.io.IOException;
import java.util.Optional;

public class MapDbKeyedFile<K, V> implements KeyedFile<K, V> {
    private final DB db;
    private final HTreeMap<K, V> map;

    public MapDbKeyedFile(File path, String mapName) {
        this.db = DBMaker.fileDB(path).fileMmapEnableIfSupported().closeOnJvmShutdown().make();
        this.map = db.hashMap(mapName, Serializer.JAVA, Serializer.JAVA).createOrOpen();
    }

    @Override
    public Optional<V> get(K key) { return Optional.ofNullable(map.get(key)); }

    @Override
    public void put(K key, V value) { map.put(key, value); db.commit(); }

    @Override
    public void update(K key, V value) { map.put(key, value); db.commit(); }

    @Override
    public void close() throws IOException { db.close(); }
}
