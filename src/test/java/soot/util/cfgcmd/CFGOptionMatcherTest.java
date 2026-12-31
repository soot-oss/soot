package soot.util.cfgcmd;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Locale;

import org.junit.Test;

import soot.CompilationDeathException;

public class CFGOptionMatcherTest {
  @Test
  public void matchesFullNamesAndPrefixesUnderTurkishLocale() {
    Locale original = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("tr-TR"));
      assertSame(CFGIntermediateRep.JIMPLE_IR, CFGIntermediateRep.getIR("JIMPLE"));
      assertSame(CFGGraphType.BRIEF_UNIT_GRAPH, CFGGraphType.getGraphType("BRIEFUNIT"));
      assertThrows(CompilationDeathException.class, () -> CFGGraphType.getGraphType("BRIEF"));
      assertThrows(CompilationDeathException.class, () -> CFGIntermediateRep.getIR("MISSING"));
    } finally {
      Locale.setDefault(original);
    }
  }
}
