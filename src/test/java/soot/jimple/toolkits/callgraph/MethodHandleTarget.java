package soot.jimple.toolkits.callgraph;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 2026 Eric Bodden and others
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

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Analyzed by {@link MethodHandleReflectionLogTest}. The log has line numbers, see there.
 */
public class MethodHandleTarget {
  public static class Item {
    public Item() {
    }

    public void used() {
    }
  }

  public static class SubItem extends Item {
    @Override
    public void used() {
    }
  }

  public static void target(String s) {
  }

  public static void neverInvoked() {
  }

  static void staticExact(MethodHandle h) throws Throwable {
    h.invokeExact("x");
  }

  static void virtual(MethodHandle h, Item i) throws Throwable {
    h.invoke(i);
  }

  static void bound(MethodHandle h) throws Throwable {
    h.invokeExact();
  }

  static Item construct(MethodHandle h) throws Throwable {
    Item created = (Item) h.invokeExact();
    return created;
  }

  static void withArguments(MethodHandle h) throws Throwable {
    h.invokeWithArguments(new Object[] { "y" });
  }

  public static void main(String[] args) throws Throwable {
    MethodHandles.Lookup l = MethodHandles.lookup();
    MethodType noArgs = MethodType.methodType(void.class);
    MethodHandle target = l.findStatic(MethodHandleTarget.class, "target", MethodType.methodType(void.class, String.class));
    l.findStatic(MethodHandleTarget.class, "neverInvoked", noArgs);
    staticExact(target);
    withArguments(target);
    construct(l.findConstructor(Item.class, noArgs));
    MethodHandle used = l.findVirtual(Item.class, "used", noArgs);
    virtual(used, new SubItem());
    bound(used.bindTo(new SubItem()));
  }
}
