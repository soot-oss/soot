package soot.util;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 1999 Patrice Pominville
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

import java.lang.reflect.Array;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * A {@link FastStack} that uses copy-on-write snapshots. An instance created from a top element and an existing array
 * shares that array with the creator and never modifies it. Mutations replace this instance's arrays, so other
 * snapshots that share the original arrays remain unchanged.
 *
 * This representation is intended for stacks that are created frequently from a cached prefix and only occasionally
 * mutated. It is not thread-safe.
 *
 * @param <T>
 *          The elements of the stack
 */
public final class CopyOnWriteFastStack<T> extends FastStack<T> {

  private static final long serialVersionUID = 1L;
  private static final Object[] EMPTY_REST = new Object[0];

  // The first element is stored separately so that the remainder array can be shared without copying. For non-empty
  // stacks, rest.length == size - 1. For an empty stack, rest == EMPTY_REST and size == 0. rest is never null.
  private T first;
  private Object[] rest;
  private int size;

  /**
   * Creates a new stack
   */
  public CopyOnWriteFastStack() {
    this.rest = EMPTY_REST;
  }

  /**
   * Creates a lightweight copy-on-write snapshot stack with the given top element and remaining elements. The array
   * must not be modified after it has been passed to this constructor.
   *
   * @param top
   *          the element at index 0
   * @param rest
   *          the elements at indices 1 and above, in order
   */
  public CopyOnWriteFastStack(T top, Object[] rest) {
    this.first = top;
    this.rest = Objects.requireNonNull(rest, "rest");
    this.size = rest.length + 1;
  }

  /**
   * Creates a stack containing the elements of the given list in the same order. If the given list is a
   * {@link CopyOnWriteFastStack}, this constructor is O(1) and the two stacks share their backing arrays until one of
   * them is mutated.
   *
   * @param elements
   *          the elements to copy
   */
  public CopyOnWriteFastStack(List<? extends T> elements) {
    Objects.requireNonNull(elements, "elements");
    if (elements instanceof CopyOnWriteFastStack<?>) {
      CopyOnWriteFastStack<?> source = (CopyOnWriteFastStack<?>) elements;
      @SuppressWarnings("unchecked")
      T sourceFirst = (T) source.first;
      this.first = sourceFirst;
      this.rest = source.rest;
      this.size = source.size;
    } else {
      setFromList(elements);
    }
  }

  @SuppressWarnings("unchecked")
  private T at(int index) {
    return index == 0 ? first : (T) rest[index - 1];
  }

  private List<T> toArrayList() {
    ArrayList<T> result = new ArrayList<>(size);
    if (size > 0) {
      result.add(first);
      for (int i = 0; i < rest.length; i++) {
        @SuppressWarnings("unchecked")
        T item = (T) rest[i];
        result.add(item);
      }
    }
    return result;
  }

  private void setFromList(List<? extends T> list) {
    Object[] elements = list.toArray();
    int newSize = elements.length;
    if (newSize == 0) {
      first = null;
      rest = EMPTY_REST;
      size = 0;
      return;
    }
    @SuppressWarnings("unchecked")
    T newFirst = (T) elements[0];
    first = newFirst;
    rest = newSize == 1 ? EMPTY_REST : Arrays.copyOfRange(elements, 1, newSize);
    size = newSize;
  }

  @Override
  public int size() {
    return size;
  }

  @Override
  public boolean isEmpty() {
    return size == 0;
  }

  @Override
  public T get(int index) {
    Objects.checkIndex(index, size);
    return at(index);
  }

  @Override
  public T getFirst() {
    if (size == 0) {
      throw new NoSuchElementException();
    }
    return first;
  }

  @Override
  public T getLast() {
    if (size == 0) {
      throw new NoSuchElementException();
    }
    return at(size - 1);
  }

  @Override
  public boolean contains(Object o) {
    return indexOf(o) >= 0;
  }

  @Override
  public int indexOf(Object o) {
    if (size == 0) {
      return -1;
    }
    if (Objects.equals(o, first)) {
      return 0;
    }
    for (int i = 0; i < rest.length; i++) {
      if (Objects.equals(o, rest[i])) {
        return i + 1;
      }
    }
    return -1;
  }

  @Override
  public int lastIndexOf(Object o) {
    if (size == 0) {
      return -1;
    }
    for (int i = rest.length - 1; i >= 0; i--) {
      if (Objects.equals(o, rest[i])) {
        return i + 1;
      }
    }
    return Objects.equals(o, first) ? 0 : -1;
  }

  @Override
  public Object[] toArray() {
    Object[] result = new Object[size];
    if (size > 0) {
      result[0] = first;
      System.arraycopy(rest, 0, result, 1, rest.length);
    }
    return result;
  }

  @Override
  @SuppressWarnings("unchecked")
  public <E> E[] toArray(E[] a) {
    Objects.requireNonNull(a);
    E[] result = a;
    if (a.length < size) {
      result = (E[]) Array.newInstance(a.getClass().getComponentType(), size);
    }
    if (size > 0) {
      result[0] = (E) first;
      for (int i = 0; i < rest.length; i++) {
        result[i + 1] = (E) rest[i];
      }
    }
    if (result.length > size) {
      result[size] = null;
    }
    return result;
  }

  @Override
  public T set(int index, T element) {
    Objects.checkIndex(index, size);
    T old = at(index);
    if (index == 0) {
      first = element;
    } else {
      Object[] newRest = rest.clone();
      newRest[index - 1] = element;
      rest = newRest;
    }
    return old;
  }

  @Override
  public boolean add(T e) {
    if (size == 0) {
      first = e;
      rest = EMPTY_REST;
      size = 1;
      return true;
    }
    Object[] newRest = Arrays.copyOf(rest, size);
    newRest[size - 1] = e;
    rest = newRest;
    size++;
    return true;
  }

  @Override
  public void add(int index, T element) {
    if (index < 0 || index > size) {
      throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
    }
    if (size == 0) {
      add(element);
      return;
    }
    if (index == size) {
      add(element);
      return;
    }
    Object[] newRest = new Object[size];
    if (index == 0) {
      newRest[0] = first;
      System.arraycopy(rest, 0, newRest, 1, rest.length);
      first = element;
    } else {
      int restIndex = index - 1;
      System.arraycopy(rest, 0, newRest, 0, restIndex);
      newRest[restIndex] = element;
      System.arraycopy(rest, restIndex, newRest, restIndex + 1, rest.length - restIndex);
    }
    rest = newRest;
    size++;
  }

  @Override
  public void addFirst(T element) {
    add(0, element);
  }

  @Override
  public void addLast(T element) {
    add(element);
  }

  @Override
  public T remove(int index) {
    Objects.checkIndex(index, size);
    T old = at(index);
    if (size == 1) {
      first = null;
      rest = EMPTY_REST;
      size = 0;
      return old;
    }
    if (index == 0) {
      @SuppressWarnings("unchecked")
      T newFirst = (T) rest[0];
      first = newFirst;
      rest = rest.length == 1 ? EMPTY_REST : Arrays.copyOfRange(rest, 1, rest.length);
    } else {
      int restIndex = index - 1;
      Object[] newRest = new Object[rest.length - 1];
      System.arraycopy(rest, 0, newRest, 0, restIndex);
      System.arraycopy(rest, restIndex + 1, newRest, restIndex, rest.length - restIndex - 1);
      rest = newRest;
    }
    size--;
    return old;
  }

  @Override
  public boolean remove(Object o) {
    int index = indexOf(o);
    if (index < 0) {
      return false;
    }
    remove(index);
    return true;
  }

  @Override
  public T removeFirst() {
    if (size == 0) {
      throw new NoSuchElementException();
    }
    return remove(0);
  }

  @Override
  public T removeLast() {
    if (size == 0) {
      throw new NoSuchElementException();
    }
    return remove(size - 1);
  }

  @Override
  public void clear() {
    first = null;
    rest = EMPTY_REST;
    size = 0;
  }

  @Override
  public boolean addAll(Collection<? extends T> c) {
    Object[] elements = c.toArray();
    if (elements.length == 0) {
      return false;
    }
    int add = elements.length;
    if (size == 0) {
      @SuppressWarnings("unchecked")
      T newFirst = (T) elements[0];
      first = newFirst;
      rest = add == 1 ? EMPTY_REST : Arrays.copyOfRange(elements, 1, add);
      size = add;
    } else {
      Object[] newRest = Arrays.copyOf(rest, size - 1 + add);
      System.arraycopy(elements, 0, newRest, size - 1, add);
      rest = newRest;
      size += add;
    }
    return true;
  }

  @Override
  public boolean addAll(int index, Collection<? extends T> c) {
    if (index < 0 || index > size) {
      throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
    }
    if (c.isEmpty()) {
      return false;
    }
    List<T> list = toArrayList();
    boolean changed = list.addAll(index, c);
    setFromList(list);
    return changed;
  }

  @Override
  public boolean removeAll(Collection<?> c) {
    if (size == 0) {
      return false;
    }
    List<T> list = toArrayList();
    boolean changed = list.removeAll(c);
    if (changed) {
      setFromList(list);
    }
    return changed;
  }

  @Override
  public boolean retainAll(Collection<?> c) {
    if (size == 0) {
      return false;
    }
    List<T> list = toArrayList();
    boolean changed = list.retainAll(c);
    if (changed) {
      setFromList(list);
    }
    return changed;
  }

  @Override
  protected void removeRange(int fromIndex, int toIndex) {
    Objects.checkFromToIndex(fromIndex, toIndex, size);
    if (fromIndex == toIndex) {
      return;
    }
    List<T> list = toArrayList();
    list.subList(fromIndex, toIndex).clear();
    setFromList(list);
  }

  @Override
  public void replaceAll(UnaryOperator<T> operator) {
    Objects.requireNonNull(operator);
    if (size == 0) {
      return;
    }
    List<T> list = toArrayList();
    list.replaceAll(operator);
    setFromList(list);
  }

  @Override
  public void sort(Comparator<? super T> c) {
    if (size <= 1) {
      return;
    }
    List<T> list = toArrayList();
    list.sort(c);
    setFromList(list);
  }

  @Override
  public boolean removeIf(Predicate<? super T> filter) {
    Objects.requireNonNull(filter);
    if (size == 0) {
      return false;
    }
    List<T> list = toArrayList();
    boolean changed = list.removeIf(filter);
    if (changed) {
      setFromList(list);
    }
    return changed;
  }

  @Override
  public void forEach(Consumer<? super T> action) {
    Objects.requireNonNull(action);
    if (size == 0) {
      return;
    }
    action.accept(first);
    for (int i = 0; i < rest.length; i++) {
      @SuppressWarnings("unchecked")
      T item = (T) rest[i];
      action.accept(item);
    }
  }

  @Override
  public boolean equals(Object o) {
    if (o == this) {
      return true;
    }
    if (!(o instanceof List)) {
      return false;
    }
    List<?> other = (List<?>) o;
    if (other.size() != size) {
      return false;
    }
    Iterator<?> it = other.iterator();
    for (int i = 0; i < size; i++) {
      if (!Objects.equals(at(i), it.next())) {
        return false;
      }
    }
    return true;
  }

  @Override
  public int hashCode() {
    int result = 1;
    if (size > 0) {
      result = 31 * result + (first == null ? 0 : first.hashCode());
      for (int i = 0; i < rest.length; i++) {
        Object item = rest[i];
        result = 31 * result + (item == null ? 0 : item.hashCode());
      }
    }
    return result;
  }

  @Override
  public Iterator<T> iterator() {
    return new SnapshotListIterator(0);
  }

  @Override
  public ListIterator<T> listIterator() {
    return new SnapshotListIterator(0);
  }

  @Override
  public ListIterator<T> listIterator(int index) {
    if (index < 0 || index > size) {
      throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
    }
    return new SnapshotListIterator(index);
  }

  @Override
  public Spliterator<T> spliterator() {
    return Spliterators.spliterator(this, Spliterator.ORDERED | Spliterator.SIZED | Spliterator.SUBSIZED);
  }

  @Override
  public List<T> subList(int fromIndex, int toIndex) {
    Objects.checkFromToIndex(fromIndex, toIndex, size);
    return new SubList(fromIndex, toIndex - fromIndex);
  }

  private final class SubList extends AbstractList<T> implements RandomAccess {
    private final int offset;
    private int subSize;

    SubList(int offset, int size) {
      this.offset = offset;
      this.subSize = size;
    }

    @Override
    public T get(int index) {
      Objects.checkIndex(index, subSize);
      return CopyOnWriteFastStack.this.get(offset + index);
    }

    @Override
    public int size() {
      return subSize;
    }

    @Override
    public T set(int index, T element) {
      Objects.checkIndex(index, subSize);
      return CopyOnWriteFastStack.this.set(offset + index, element);
    }

    @Override
    public void add(int index, T element) {
      if (index < 0 || index > subSize) {
        throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + subSize);
      }
      CopyOnWriteFastStack.this.add(offset + index, element);
      subSize++;
    }

    @Override
    public boolean addAll(int index, Collection<? extends T> c) {
      if (index < 0 || index > subSize) {
        throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + subSize);
      }
      int oldSize = CopyOnWriteFastStack.this.size;
      if (!CopyOnWriteFastStack.this.addAll(offset + index, c)) {
        return false;
      }
      subSize += CopyOnWriteFastStack.this.size - oldSize;
      return true;
    }

    @Override
    public T remove(int index) {
      Objects.checkIndex(index, subSize);
      T old = CopyOnWriteFastStack.this.remove(offset + index);
      subSize--;
      return old;
    }

    @Override
    protected void removeRange(int fromIndex, int toIndex) {
      Objects.checkFromToIndex(fromIndex, toIndex, subSize);
      if (fromIndex == toIndex) {
        return;
      }
      CopyOnWriteFastStack.this.removeRange(offset + fromIndex, offset + toIndex);
      subSize -= toIndex - fromIndex;
    }
  }

  @Override
  public Object clone() {
    if (size == 0) {
      return new CopyOnWriteFastStack<T>();
    }
    return new CopyOnWriteFastStack<T>(first, rest);
  }

  @Override
  public void ensureCapacity(int minCapacity) {
    // No backing capacity to reserve; mutations allocate their new array directly.
  }

  @Override
  public void trimToSize() {
    // No excess backing capacity to trim.
  }

  private final class SnapshotListIterator implements ListIterator<T> {
    private int cursor;
    private int lastRet = -1;

    SnapshotListIterator(int index) {
      this.cursor = index;
    }

    @Override
    public boolean hasNext() {
      return cursor < CopyOnWriteFastStack.this.size;
    }

    @Override
    public T next() {
      int i = cursor;
      if (i >= CopyOnWriteFastStack.this.size) {
        throw new NoSuchElementException();
      }
      cursor = i + 1;
      lastRet = i;
      return CopyOnWriteFastStack.this.get(i);
    }

    @Override
    public boolean hasPrevious() {
      return cursor > 0;
    }

    @Override
    public T previous() {
      int i = cursor - 1;
      if (i < 0) {
        throw new NoSuchElementException();
      }
      cursor = i;
      lastRet = i;
      return CopyOnWriteFastStack.this.get(i);
    }

    @Override
    public int nextIndex() {
      return cursor;
    }

    @Override
    public int previousIndex() {
      return cursor - 1;
    }

    @Override
    public void remove() {
      if (lastRet < 0) {
        throw new IllegalStateException();
      }
      CopyOnWriteFastStack.this.remove(lastRet);
      cursor = lastRet;
      lastRet = -1;
    }

    @Override
    public void set(T e) {
      if (lastRet < 0) {
        throw new IllegalStateException();
      }
      CopyOnWriteFastStack.this.set(lastRet, e);
    }

    @Override
    public void add(T e) {
      CopyOnWriteFastStack.this.add(cursor, e);
      cursor++;
      lastRet = -1;
    }
  }
}
