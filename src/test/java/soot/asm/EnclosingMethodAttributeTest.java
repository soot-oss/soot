package soot.asm;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 2026 Soot contributors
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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import com.google.common.io.Files;

import java.io.File;
import java.io.IOException;
import java.util.Collections;

import org.junit.Before;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import soot.G;
import soot.PackManager;
import soot.Scene;
import soot.options.Options;

/**
 * Tests that the ASM backend writes the {@code EnclosingMethod} attribute for local and anonymous classes only, but not for
 * member classes (JVMS 4.7.7). See <a href="https://github.com/soot-oss/soot/issues/1849">soot-oss/soot#1849</a>.
 */
public class EnclosingMethodAttributeTest {

  private static final String OUTER = "sample/Outer";

  private File inDir;
  private File outDir;

  @Before
  public void setUp() throws IOException {
    inDir = Files.createTempDir();
    outDir = Files.createTempDir();
  }

  @Test
  public void memberClassHasNoEnclosingMethod() throws IOException {
    assertNull(roundTrip(OUTER + "$Member", OUTER, "Member", null));
  }

  @Test
  public void anonymousClassInFieldInitializerKeepsEnclosingClass() throws IOException {
    String[] enclosingMethod = { OUTER, null, null };
    assertArrayEquals(enclosingMethod, roundTrip(OUTER + "$1", null, null, enclosingMethod));
  }

  @Test
  public void localClassKeepsEnclosingMethod() throws IOException {
    String[] enclosingMethod = { OUTER, "run", "()V" };
    assertArrayEquals(enclosingMethod, roundTrip(OUTER + "$1Local", null, "Local", enclosingMethod));
  }

  /**
   * Runs Soot on a class with the given InnerClasses entry and EnclosingMethod attribute.
   *
   * @return owner, name and descriptor of the EnclosingMethod attribute in the output, or null if there is no such attribute
   */
  private String[] roundTrip(String name, String outerName, String innerName, String[] enclosingMethod) throws IOException {
    ClassWriter cw = new ClassWriter(0);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_SUPER, name, null, "java/lang/Object", null);
    if (enclosingMethod != null) {
      cw.visitOuterClass(enclosingMethod[0], enclosingMethod[1], enclosingMethod[2]);
    }
    cw.visitInnerClass(name, outerName, innerName, 0);
    cw.visitEnd();
    File inFile = new File(inDir, name + ".class");
    Files.createParentDirs(inFile);
    Files.write(cw.toByteArray(), inFile);

    G.reset();
    Options.v().set_process_dir(Collections.singletonList(inDir.getAbsolutePath()));
    Options.v().set_prepend_classpath(true);
    Options.v().set_allow_phantom_refs(true);
    Options.v().set_output_dir(outDir.getAbsolutePath());
    Options.v().set_output_format(Options.output_format_class);
    Scene.v().loadNecessaryClasses();
    PackManager.v().writeOutput();

    final String[][] result = new String[1][];
    ClassReader cr = new ClassReader(Files.toByteArray(new File(outDir, name + ".class")));
    cr.accept(new ClassVisitor(Opcodes.ASM9) {
      @Override
      public void visitOuterClass(String owner, String methodName, String descriptor) {
        result[0] = new String[] { owner, methodName, descriptor };
      }
    }, 0);
    return result[0];
  }
}
