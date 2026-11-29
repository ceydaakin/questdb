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

/**
 * A function in a view's stored SQL that fails while the rows stream reports the position of the
 * view's name in the query the user sent, not its own position in the view's text.
 */
public class ViewRuntimeErrorPositionTest extends AbstractViewTest {

    @Test
    public void testNestedViewReportsOutermostReference() throws Exception {
        assertMemoryLeak(() -> {
            createNullStrideTable();
            execute("CREATE VIEW vd AS (SELECT dateadd(u, n, ts) d FROM t2)");
            execute("CREATE VIEW vo AS (SELECT d FROM vd)");
            drainWalAndViewQueues();

            // "SELECT * FROM vo" is 16 characters long, vd's dateadd stride sits at 18 in vd's text
            assertQuery("SELECT * FROM vo")
                    .noLeakCheck()
                    .fails(14, "`null` is not a valid stride");
        });
    }

    @Test
    public void testPlainQueryKeepsFunctionPosition() throws Exception {
        assertMemoryLeak(() -> {
            createNullStrideTable();
            assertQuery("SELECT dateadd(u, n, ts) d FROM t2")
                    .noLeakCheck()
                    .fails(18, "`null` is not a valid stride");
        });
    }

    @Test
    public void testViewInSubqueryReportsViewReference() throws Exception {
        assertMemoryLeak(() -> {
            createNullStrideTable();
            execute("CREATE VIEW vd AS (SELECT dateadd(u, n, ts) d FROM t2)");
            drainWalAndViewQueues();

            assertQuery("SELECT d FROM (SELECT * FROM vd)")
                    .noLeakCheck()
                    .fails(29, "`null` is not a valid stride");
        });
    }

    @Test
    public void testViewReportsViewReference() throws Exception {
        assertMemoryLeak(() -> {
            createNullStrideTable();
            execute("CREATE VIEW vd AS (SELECT dateadd(u, n, ts) d FROM t2)");
            drainWalAndViewQueues();

            assertQuery("SELECT * FROM vd")
                    .noLeakCheck()
                    .fails(14, "`null` is not a valid stride");
        });
    }

    private static void createNullStrideTable() throws Exception {
        execute("CREATE TABLE t2 (u CHAR, n INT, ts TIMESTAMP)");
        execute("INSERT INTO t2 VALUES ('d', null, '2024-01-01')");
    }
}
