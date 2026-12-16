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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import soot.G;
import soot.Local;
import soot.PackManager;
import soot.PointsToSet;
import soot.Scene;
import soot.SootClass;
import soot.SootMethod;
import soot.Type;
import soot.options.Options;

/**
 * Method handles in a TamiFlex log. The log was recorded by running {@link MethodHandleTarget} with TamiFlex's Play-Out agent
 * from https://github.com/secure-software-engineering/tamiflex/pull/44 and has line numbers of that class.
 */
public class MethodHandleReflectionLogTest {
  private static final String TARGET = MethodHandleTarget.class.getName();
  private static final String LOG = "src/test/resources/soot/jimple/toolkits/callgraph/method-handles.log";

  private void run(boolean withLog) {
    G.reset();
    Options.v().set_whole_program(true);
    Options.v().set_prepend_classpath(true);
    Options.v().set_allow_phantom_refs(true);
    Options.v().set_no_bodies_for_excluded(true);
    Options.v().set_output_format(Options.output_format_none);
    Options.v().set_soot_classpath("target/test-classes");
    Options.v().setPhaseOption("cg.spark", "enabled:true");
    if (withLog) {
      Options.v().setPhaseOption("cg", "reflection-log:" + LOG);
    }
    SootClass c = Scene.v().forceResolve(TARGET, SootClass.BODIES);
    c.setApplicationClass();
    Scene.v().loadNecessaryClasses();
    Scene.v().setEntryPoints(Collections.singletonList(c.getMethodByName("main")));
    PackManager.v().getPack("cg").apply();
  }

  @Before
  public void setUp() {
    run(true);
  }

  @After
  public void tearDown() {
    G.reset();
  }

  private static SootMethod method(String name) {
    return Scene.v().getSootClass(TARGET).getMethodByName(name);
  }

  /** Targets of method handles that the given method calls. */
  private static Set<String> handleTargets(String caller) {
    Set<String> res = new HashSet<>();
    for (Iterator<Edge> it = Scene.v().getCallGraph().edgesOutOf(method(caller)); it.hasNext();) {
      Edge e = it.next();
      if (e.kind() == soot.Kind.REFL_METHODHANDLE_INVOKE) {
        res.add(e.tgt().getSignature());
      }
    }
    return res;
  }

  private static Set<Type> typesOf(Local l) {
    PointsToSet pts = Scene.v().getPointsToAnalysis().reachingObjects(l);
    return pts.possibleTypes();
  }

  private static Local localOfType(SootMethod m, String type) {
    return m.getActiveBody().getLocals().stream().filter(l -> l.getType().toString().equals(type)).findFirst().get();
  }

  @Test
  public void staticMethod() {
    Set<String> target = Collections.singleton("<" + TARGET + ": void target(java.lang.String)>");
    assertEquals(target, handleTargets("staticExact"));
    assertEquals(target, handleTargets("withArguments"));
    // the argument reaches the parameter
    assertEquals(Collections.singleton("java.lang.String"), names(typesOf(method("target").getActiveBody().getParameterLocal(0))));
  }

  @Test
  public void constructor() {
    assertEquals(Collections.singleton("<" + TARGET + "$Item: void <init>()>"), handleTargets("construct"));
    // the new object is the result of the call
    assertEquals(Collections.singleton(TARGET + "$Item"), names(typesOf(localOfType(method("construct"), TARGET + "$Item"))));
  }

  @Test
  public void instanceMethod() {
    String used = "<" + TARGET + "$SubItem: void used()>";
    assertTrue(handleTargets("virtual").contains(used));
    // the log has the declared method Item.used, as the receiver was bound to the handle before
    assertTrue(handleTargets("bound").contains(used));
    SootMethod m = Scene.v().getMethod(used);
    assertEquals(Collections.singleton(TARGET + "$SubItem"), names(typesOf(m.getActiveBody().getThisLocal())));
  }

  @Test
  public void handleThatIsNeverInvoked() {
    assertFalse(Scene.v().getReachableMethods().contains(method("neverInvoked")));
  }

  @Test
  public void withoutLog() {
    assertTrue(Scene.v().getReachableMethods().contains(method("target")));
    run(false);
    assertFalse(Scene.v().getReachableMethods().contains(method("target")));
  }

  private static Set<String> names(Set<Type> types) {
    Set<String> res = new HashSet<>();
    for (Type t : types) {
      res.add(t.toString());
    }
    return res;
  }
}
