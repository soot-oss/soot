package soot.jimple.toolkits.callgraph;

/*-
 * #%L
 * Soot - a J*va Optimization Framework
 * %%
 * Copyright (C) 1997 - 2026 Raja Vallée-Rai and others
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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import soot.G;
import soot.jimple.toolkits.callgraph.VirtualEdgesSummaries.VirtualEdge;

/**
 * Tests that multiple {@code <edge>} elements for the same static method are merged instead of the last one silently
 * replacing the earlier ones (the behavior for instance invokes).
 */
public class VirtualEdgesSummariesStaticMergeTest {

  private static final String XML_HEADER = "<?xml version=\"1.0\"?><virtualedges>";
  private static final String XML_FOOTER = "</virtualedges>";
  private static final String SIG = "<com.example.Lib: void register(java.lang.Runnable,java.lang.Runnable)>";
  private static final String EDGE = "<edge><source invoketype=\"static\" signature=\""
      + SIG.replace("<", "&lt;").replace(">", "&gt;") + "\"/>"
      + "<targets><direct index=\"%d\" subsignature=\"void run()\" target-position=\"argument\"/></targets></edge>";

  @Before
  public void resetSoot() {
    G.reset();
  }

  private VirtualEdgesSummaries load(String edgesXml) throws Exception {
    return new TestableVirtualEdgesSummaries(XML_HEADER + edgesXml + XML_FOOTER);
  }

  @Test
  public void singleStaticEdgeIsUnchanged() throws Exception {
    VirtualEdge e = load(String.format(EDGE, 0)).getVirtualEdgesMatchingFunction(SIG);
    assertNotNull(e);
    assertEquals(1, e.getTargets().size());
  }

  @Test
  public void mergesTargetsOfStaticEdgesWithSameSignature() throws Exception {
    VirtualEdge e = load(String.format(EDGE, 0) + String.format(EDGE, 1)).getVirtualEdgesMatchingFunction(SIG);
    assertNotNull(e);
    assertEquals(2, e.getTargets().size());
  }

  /** Exposes {@code loadSummaries} for testing without needing a real {@code virtualedges.xml} file on disk. */
  private static final class TestableVirtualEdgesSummaries extends VirtualEdgesSummaries {
    TestableVirtualEdgesSummaries(String xml) throws Exception {
      super(Collections.emptyList());
      loadSummaries(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
  }
}
