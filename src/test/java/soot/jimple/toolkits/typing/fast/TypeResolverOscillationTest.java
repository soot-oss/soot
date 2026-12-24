package soot.jimple.toolkits.typing.fast;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 2026 Marc Miltenberger
 *
 * All rights reserved.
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

import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import org.junit.Test;

import soot.ArrayType;
import soot.G;
import soot.IntType;
import soot.Local;
import soot.LongType;
import soot.Modifier;
import soot.RefType;
import soot.Scene;
import soot.SootClass;
import soot.SootMethod;
import soot.Type;
import soot.UnitPatchingChain;
import soot.UnknownType;
import soot.VoidType;
import soot.jimple.Jimple;
import soot.jimple.JimpleBody;
import soot.options.JBTROptions;

/**
 * Regression test for the typing slowdown/OOM described in soot-oss/soot#2333.
 *
 * <p>
 * If a local has more than one allowed type, the type resolver must not switch back and forth between the equally valid
 * candidates. Otherwise every worklist iteration clones the whole typing again, which grows exponentially and ends in
 * an {@link OutOfMemoryError} or the maximum-iteration guard.
 */
public class TypeResolverOscillationTest {

  /**
   * Classes that have to be registered before the {@link soot.toolkits.exceptions.ThrowableSet.Manager} can be
   * initialized.
   */
  private static final String[] REQUIRED_CLASSES = { "java.lang.Throwable", "java.lang.Exception",
      "java.lang.RuntimeException", "java.lang.Error", "java.lang.InstantiationError", "java.lang.ClassCircularityError" };

  @Test
  public void doesNotOscillateBetweenAllowedTypes() {
    initScene();
    RefType object = Scene.v().getObjectType();
    ArrayType longArray = ArrayType.v(LongType.v(), 1);

    List<Type> parameterTypes = Arrays.<Type>asList(object, longArray);
    JimpleBody body = newBody("TypeResolverOscillationTestDummy", parameterTypes);
    Local a = body.getParameterLocal(0);
    Local b = body.getParameterLocal(1);
    Local v = addLocal(body, "v", UnknownType.v());
    Local o = addLocal(body, "o", object);

    UnitPatchingChain units = body.getUnits();
    units.add(Jimple.v().newAssignStmt(v, a));
    units.add(Jimple.v().newAssignStmt(v, b));
    // Self assignment: defines a dependency from v to the statement itself, so every
    // type change forces the statement to be re-processed.
    units.add(Jimple.v().newAssignStmt(v, v));
    units.add(Jimple.v().newAssignStmt(o, v));
    units.add(Jimple.v().newReturnVoidStmt());

    TypeResolver resolver = new TypeResolver(body, newOptions()) {
      @Override
      protected Collection<Type> reduceToAllowedTypesForLocal(Collection<Type> lcas, Local l) {
        if (l == v) {
          // Simulate the definite constraints produced by DexBody for array locals that are
          // also used as plain Objects.
          return Arrays.<Type>asList(object, longArray);
        }
        return super.reduceToAllowedTypesForLocal(lcas, l);
      }
    };

    resolver.inferTypes();

    Type result = v.getType();
    assertTrue("unexpected type for v: " + result,
        TypeResolver.typesEqual(result, object) || TypeResolver.typesEqual(result, longArray));
    assertTrue("unexpected type for o: " + o.getType(), TypeResolver.typesEqual(o.getType(), object));
    body.validate();
  }

  @Test
  public void promotesWeakObjectConstantTyping() {
    initScene();
    RefType object = Scene.v().getObjectType();
    ArrayType intArray = ArrayType.v(IntType.v(), 1);

    JimpleBody body = newBody("TypeResolverWeakObjectTestDummy", Collections.<Type>singletonList(intArray));
    Local a = body.getParameterLocal(0);
    // A declared weak object type ends up as a constant typing, which shadows the inner typing.
    Local w = addLocal(body, "w", new WeakObjectType(object.toString()));
    Local o = addLocal(body, "o", object);

    UnitPatchingChain units = body.getUnits();
    units.add(Jimple.v().newAssignStmt(w, a));
    units.add(Jimple.v().newAssignStmt(o, w));
    units.add(Jimple.v().newReturnVoidStmt());

    TypeResolver resolver = new TypeResolver(body, newOptions());
    resolver.inferTypes();

    assertTrue("unexpected type for w: " + w.getType(), TypeResolver.typesEqual(w.getType(), object));
    assertTrue("unexpected type for o: " + o.getType(), TypeResolver.typesEqual(o.getType(), object));
    body.validate();
  }

  private static void initScene() {
    G.reset();
    Scene.v().addClass(new SootClass("java.lang.Object", Modifier.PUBLIC));
    for (String name : REQUIRED_CLASSES) {
      Scene.v().addClass(new SootClass(name, Modifier.PUBLIC));
    }
  }

  private static JBTROptions newOptions() {
    return new JBTROptions(new HashMap<String, String>());
  }

  /** Creates a class with a single static method and a body whose parameters are already typed. */
  private static JimpleBody newBody(String className, List<Type> parameterTypes) {
    SootClass cl = new SootClass(className, Modifier.PUBLIC);
    Scene.v().addClass(cl);
    SootMethod method = new SootMethod("test", parameterTypes, VoidType.v(), Modifier.PUBLIC | Modifier.STATIC);
    cl.addMethod(method);
    JimpleBody body = Jimple.v().newBody(method);
    method.setActiveBody(body);
    for (int i = 0; i < parameterTypes.size(); i++) {
      Type type = parameterTypes.get(i);
      Local parameter = Jimple.v().newLocal("p" + i, type);
      body.getLocals().add(parameter);
      body.getUnits().add(Jimple.v().newIdentityStmt(parameter, Jimple.v().newParameterRef(type, i)));
    }
    return body;
  }

  private static Local addLocal(JimpleBody body, String name, Type type) {
    Local local = Jimple.v().newLocal(name, type);
    body.getLocals().add(local);
    return local;
  }
}
