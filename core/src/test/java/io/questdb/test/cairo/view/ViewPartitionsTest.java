/*+*****************************************************************************
 *     ___                  _   ____  ____
 *    / _ \ _   _  ___  ___| |_|  _ \| __ )
 *   | | | | | | |/ _ \/ __| __| | | |  _ \
 *   | |_| | |_| |  __/\__ \ |_| |_| | |_) |
 *    \__\_\\__,_|\___||___/\__|____/|____/
 *
 *  Copyright (c) 2014-2019 Appsicle
 *  Copyright (c) 2019-2024 QuestDB
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 ******************************************************************************/

package io.questdb.test.cairo.view;

import org.junit.Test;

// A view has no partitions: SHOW PARTITIONS and table_partitions() reject it at compile time,
// at the view name, instead of failing at execution with a critical reader error.
public class ViewPartitionsTest extends AbstractViewTest {

    @Test
    public void testShowPartitionsAndTablePartitionsRejectView() throws Exception {
        assertMemoryLeak(() -> {
            execute("CREATE TABLE t (ts TIMESTAMP) TIMESTAMP(ts) PARTITION BY DAY WAL");
            createView("v", "SELECT * FROM t", "t");

            final String msg = "table name expected, got view name";
            assertException("SHOW PARTITIONS FROM v", 21, msg);
            assertException("SELECT * FROM table_partitions('v')", 31, msg);
            assertException("EXPLAIN SELECT * FROM table_partitions('v')", 39, msg);
            assertException("CREATE VIEW w AS (SELECT * FROM table_partitions('v'))", 49, msg);

            // the base table still answers both
            execute("INSERT INTO t VALUES ('2024-01-01T00:00:00.000000Z')");
            drainWalQueue();
            assertQuery("SELECT name, numRows FROM table_partitions('t')")
                    .noRandomAccess()
                    .expectSize()
                    .returns("""
                            name\tnumRows
                            2024-01-01\t1
                            """);
            assertQuery("SELECT name, numRows FROM (SHOW PARTITIONS FROM t)")
                    .noRandomAccess()
                    .expectSize()
                    .returns("""
                            name\tnumRows
                            2024-01-01\t1
                            """);
        });
    }
}
