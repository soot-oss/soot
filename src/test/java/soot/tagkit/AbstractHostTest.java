package soot.tagkit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

import org.junit.Test;

/**
 * Tests the tag handling of {@link AbstractHost}, in particular that creating the tag list concurrently does not lose tags.
 */
public class AbstractHostTest {

  @Test
  public void concurrentAddTagDoesNotLoseTags() throws Exception {
    final int threads = 8;
    final int tagsPerThread = 500;
    final AbstractHost host = new AbstractHost();
    final CountDownLatch start = new CountDownLatch(1);
    final List<Thread> workers = new ArrayList<>();

    for (int t = 0; t < threads; t++) {
      final int threadId = t;
      Thread worker = new Thread(() -> {
        try {
          start.await();
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          return;
        }
        for (int i = 0; i < tagsPerThread; i++) {
          host.addTag(new StringTag(threadId + ":" + i));
        }
      });
      workers.add(worker);
      worker.start();
    }

    start.countDown();
    for (Thread worker : workers) {
      worker.join();
    }

    Set<String> infos = new HashSet<>();
    for (Tag tag : host.getTags()) {
      assertNotNull(tag);
      infos.add(((StringTag) tag).getInfo());
    }
    assertEquals(threads * tagsPerThread, infos.size());
  }

  @Test
  public void getOrComputeTagReturnsSameInstance() {
    AbstractHost host = new AbstractHost();
    List<StringTag> created = new ArrayList<>();
    Tag first = host.getOrComputeTag(StringTag.NAME, () -> {
      StringTag tag = new StringTag("first");
      created.add(tag);
      return tag;
    });
    Tag second = host.getOrComputeTag(StringTag.NAME, () -> {
      StringTag tag = new StringTag("second");
      created.add(tag);
      return tag;
    });

    assertSame(first, second);
    assertEquals(1, created.size());
    assertEquals(1, host.getTags().size());
  }

  @Test
  public void addTagAfterRemoveAllTags() {
    AbstractHost host = new AbstractHost();
    host.addTag(new StringTag("first"));
    host.removeAllTags();
    assertTrue(host.getTags().isEmpty());

    StringTag tag = new StringTag("second");
    host.addTag(tag);
    assertEquals(1, host.getTags().size());
    assertSame(tag, host.getTag(StringTag.NAME));
  }
}
