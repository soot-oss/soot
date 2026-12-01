package soot.dotnet;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 2026 Marc Miltenberger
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

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.Test;

/**
 * Failure reports of the decompiler. An exception cannot travel through the JNI boundary, so the reason is transported
 * in the protobuf answer and has to be logged by the caller instead of surfacing as an empty body only.
 */
public class DotnetErrorReportingTest extends AbstractDotnetTestingFramework {

  /** Captured stderr of the last call; the logger (slf4j-simple) writes there. */
  private String log;

  /** Runs the action and captures what it logs. */
  private void capture(Runnable action) {
    PrintStream original = System.err;
    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    System.setErr(new PrintStream(buffer));
    try {
      action.run();
    } finally {
      System.setErr(original);
    }
    log = buffer.toString();
  }

  private boolean loggedContains(String fragment) {
    return log.contains(fragment);
  }

  @Test
  public void missingMethodIsReported() {
    AssemblyFile assembly = new AssemblyFile(TARGET_ASSEMBLY);

    AssemblyFile assemblyToUse = assembly;
    assertNull("A missing method must not yield a body", captured(
        () -> assemblyToUse.getMethodBody(TEST_NAMESPACE + "Statements", "DoesNotExist", 12345)));
    assertTrue("The reason must name the method", loggedContains("DoesNotExist"));
    assertTrue("The reason must name the failure", loggedContains("MemberNotExistException"));
  }

  @Test
  public void missingPropertyIsReported() {
    AssemblyFile assembly = new AssemblyFile(TARGET_ASSEMBLY);

    AssemblyFile assemblyToUse = assembly;
    assertNull("A missing property must not yield a body", captured(
        () -> assemblyToUse.getMethodBodyOfProperty(TEST_NAMESPACE + "Statements", "DoesNotExist", true)));
    assertTrue("The reason must name the property", loggedContains("Property DoesNotExist does not exist"));
  }

  /** Captures the action and returns its result. */
  private <T> T captured(java.util.function.Supplier<T> action) {
    T[] result = newResultHolder();
    capture(() -> result[0] = action.get());
    return result[0];
  }

  @SuppressWarnings("unchecked")
  private static <T> T[] newResultHolder() {
    return (T[]) new Object[1];
  }

  @Test
  public void readableAssemblyStillYieldsTypesAndBody() {
    AssemblyFile assembly = new AssemblyFile(TARGET_ASSEMBLY);

    assertNotNull("Types must be read", assembly.getAllTypes());

    // The PE token is resolved through the type definition; a token of 0 is not supported.
    int peToken = 0;
    for (soot.dotnet.proto.ProtoAssemblyAllTypes.MethodDefinition candidate
        : assembly.getTypeDefinition(TEST_NAMESPACE + "Statements").getMethodsList()) {
      if (candidate.getName().equals("Throw")) {
        peToken = candidate.getPeToken();
      }
    }
    soot.dotnet.proto.ProtoIlInstructions.IlFunctionMsg msg
        = assembly.getMethodBody(TEST_NAMESPACE + "Statements", "Throw", peToken);
    assertNotNull("The body must be read", msg);
    assertTrue("No error expected, got: " + msg.getError(), msg.getError().isEmpty());
    assertTrue("The body must contain blocks", msg.getBody().getBlocksCount() > 0);
  }
}
