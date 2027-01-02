package soot.util;

import java.util.Collection;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 2002 Ondrej Lhotak
 * %%
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation, either version 2.1 of the
 * License, or (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Lesser Public License for more details.
 * 
 * You should have received a copy of the GNU General Lesser Public
 * License along with this program.  If not, see
 * <http://www.gnu.org/licenses/lgpl-2.1.html>.
 * #L%
 */

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * A concurrent version of the {@link HashMultiMap}
 *
 * @author Steven Arzt
 */
public class ConcurrentHashMultiMap<K, V> extends AbstractMultiMap<K, V> {

  private static final long serialVersionUID = -3182515910302586044L;

  private static final class ValueSet<V> implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    final ConcurrentMap<V, V> map;
    final Set<V> unmodifiableView;

    ValueSet(ConcurrentMap<V, V> map) {
      this.map = map;
      this.unmodifiableView = Collections.unmodifiableSet(map.keySet());
    }

    @Override
    public String toString() {
      return map.toString();
    }
  }

  private final Map<K, ValueSet<V>> m = new ConcurrentHashMap<K, ValueSet<V>>(0);

  private final Function<? super K, ? extends ValueSet<V>> createNewSet = new Function<Object, ValueSet<V>>() {

    @Override
    public ValueSet<V> apply(Object t) {
      return new ValueSet<V>(newSet());
    }

  };

  public ConcurrentHashMultiMap() {
  }

  public ConcurrentHashMultiMap(MultiMap<K, V> m) {
    putAll(m);
  }

  @Override
  public int numKeys() {
    return m.size();
  }

  @Override
  public boolean containsKey(Object key) {
    return m.containsKey(key);
  }

  @Override
  public boolean containsValue(V value) {
    for (ValueSet<V> s : m.values()) {
      if (s.map.containsKey(value)) {
        return true;
      }
    }
    return false;
  }

  protected ConcurrentMap<V, V> newSet() {
    return new ConcurrentHashMap<V, V>();
  }

  private ConcurrentMap<V, V> findSet(K key) {
    return m.computeIfAbsent(key, createNewSet).map;
  }

  @Override
  public boolean put(K key, V value) {
    return findSet(key).put(value, value) == null;
  }

  public V putIfAbsent(K key, V value) {
    return findSet(key).putIfAbsent(value, value);
  }

  /**
   * Adds a value to the set for the given key and returns whether the key was newly
   * created.
   */
  public boolean putAndCheckKeyCreated(K key, V value) {
    boolean[] keyCreated = new boolean[1];
    ConcurrentMap<V, V> s = m.computeIfAbsent(key, k -> {
      keyCreated[0] = true;
      return new ValueSet<V>(newSet());
    }).map;
    s.put(value, value);
    return keyCreated[0];
  }

  private class PutAllCreate implements Function<Object, ValueSet<V>> {

    private Collection<V> values;
    private Boolean result;

    public PutAllCreate(Collection<V> values) {
      this.values = values;
    }

    @Override
    public ValueSet<V> apply(Object t) {
      ConcurrentMap<V, V> newSet = newSet();
      result = false;
      for (V v : values) {
        if (newSet.put(v, v) != null) {
          result = true;
        }
      }
      return new ValueSet<V>(newSet);
    }

  }

  @Override
  public boolean putAll(K key, Collection<V> values) {
    if (values == null || values.isEmpty()) {
      return false;
    }

    PutAllCreate create = new PutAllCreate(values);
    ConcurrentMap<V, V> s = m.computeIfAbsent(key, create).map;

    Boolean r = create.result;
    if (r != null) {
      return r;
    }
    // We need to add the elements to the already existing set
    boolean ok = false;
    for (V v : values) {
      if (s.put(v, v) == null) {
        ok = true;
      }
    }

    return ok;
  }

  @Override
  public boolean remove(K key, V value) {
    ValueSet<V> entry = m.get(key);
    if (entry == null) {
      return false;
    }
    ConcurrentMap<V, V> s = entry.map;
    boolean ret = s.remove(value) != null;
    if (s.isEmpty()) {
      m.remove(key);
    }
    return ret;
  }

  @Override
  public boolean remove(K key) {
    return null != m.remove(key);
  }

  @Override
  public boolean removeAll(K key, Collection<V> values) {
    ValueSet<V> entry = m.get(key);
    if (entry == null) {
      return false;
    }
    ConcurrentMap<V, V> s = entry.map;
    boolean ret = false;
    for (V v : values) {
      if (s.remove(v) != null) {
        ret = true;
      }
    }
    if (s.isEmpty()) {
      m.remove(key);
    }
    return ret;
  }

  @Override
  public Set<V> get(K o) {
    ValueSet<V> ret = m.get(o);
    if (ret == null) {
      return Collections.emptySet();
    } else {
      return ret.unmodifiableView;
    }
  }

  @Override
  public Set<K> keySet() {
    return m.keySet();
  }

  @Override
  public Set<V> values() {
    Set<V> ret = new HashSet<V>(m.size());
    for (ValueSet<V> s : m.values()) {
      ret.addAll(s.map.keySet());
    }
    return ret;
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof MultiMap)) {
      return false;
    }
    @SuppressWarnings("unchecked")
    MultiMap<K, V> mm = (MultiMap<K, V>) o;
    if (!keySet().equals(mm.keySet())) {
      return false;
    }
    for (Map.Entry<K, ValueSet<V>> e : m.entrySet()) {
      Map<V, V> s = e.getValue().map;
      if (!s.equals(mm.get(e.getKey()))) {
        return false;
      }
    }
    return true;
  }

  @Override
  public int hashCode() {
    int result = 0;
    for (Map.Entry<K, ValueSet<V>> e : m.entrySet()) {
      result += e.getKey().hashCode() ^ e.getValue().map.hashCode();
    }
    return result;
  }

  @Override
  public int size() {
    return m.size();
  }

  @Override
  public void clear() {
    m.clear();
  }

  @Override
  public String toString() {
    return m.toString();
  }
}
