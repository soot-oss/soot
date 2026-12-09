package soot.util;

import java.util.HashMap;
import java.util.Map;

import com.google.errorprone.annotations.ThreadSafe;

/**
 * A class that numbers strings, so they can be placed in bitsets.
 *
 * @author Ondrej Lhotak
 */
@ThreadSafe
public class StringNumberer extends ArrayNumberer<NumberedString> {

  private final Map<String, NumberedString> stringToNumbered = new HashMap<String, NumberedString>(1024);

  public synchronized NumberedString findOrAdd(String s) {
    NumberedString ret = stringToNumbered.get(s);
    if (ret == null) {
      ret = new NumberedString(s);
      stringToNumbered.put(s, ret);
      add(ret);
    }
    return ret;
  }

  public NumberedString find(String s) {
    return stringToNumbered.get(s);
  }
}
