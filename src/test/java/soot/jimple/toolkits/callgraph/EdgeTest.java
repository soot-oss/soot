package soot.jimple.toolkits.callgraph;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 1997 - 2018 Raja Vallée-Rai and others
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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.mockito.Mockito;
import soot.Kind;
import soot.jimple.DynamicInvokeExpr;
import soot.jimple.InterfaceInvokeExpr;
import soot.jimple.InvokeExpr;
import soot.jimple.SpecialInvokeExpr;
import soot.jimple.StaticInvokeExpr;
import soot.jimple.VirtualInvokeExpr;

public class EdgeTest {

  @Test
  public void mapsInvokeExpressionsToEdgeKinds() {
    assertEquals(Kind.VIRTUAL, Edge.ieToKind(Mockito.mock(VirtualInvokeExpr.class)));
    assertEquals(Kind.SPECIAL, Edge.ieToKind(Mockito.mock(SpecialInvokeExpr.class)));
    assertEquals(Kind.INTERFACE, Edge.ieToKind(Mockito.mock(InterfaceInvokeExpr.class)));
    assertEquals(Kind.STATIC, Edge.ieToKind(Mockito.mock(StaticInvokeExpr.class)));
  }

  @Test
  public void unsupportedInvokeExpressionNamesItsType() {
    InvokeExpr dynamic = Mockito.mock(DynamicInvokeExpr.class);
    try {
      Edge.ieToKind(dynamic);
      fail("expected an exception for an invokedynamic expression");
    } catch (RuntimeException e) {
      assertNotNull(e.getMessage());
      assertTrue(e.getMessage(), e.getMessage().contains("DynamicInvokeExpr"));
    }
  }
}
