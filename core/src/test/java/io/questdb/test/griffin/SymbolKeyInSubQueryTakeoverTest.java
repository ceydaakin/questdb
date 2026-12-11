/*+*****************************************************************************
 *     ___                  _   ____  ____
 *    / _ \ _   _  ___  ___| |_|  _ \| __ )
 *   | | | | | | |/ _ \/ __| __| | | |  _ \
 *   | |_| | |_| |  __/\__ \ |_| |_| | |_) |
 *    \__\_\\__,_|\___||___/\__|____/|____/
 *
 *  Copyright (c) 2014-2019 Appsicle
 *  Copyright (c) 2019-2026 QuestDB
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

package io.questdb.test.griffin;

import io.questdb.test.AbstractCairoTest;
import org.junit.Test;

/**
 * An {@code IN (sub-query)} on one indexed SYMBOL followed by a key predicate on another,
 * more selective, indexed SYMBOL. The second predicate takes over the key column, so the
 * sub-query must go back to the residual filter instead of being looked up in the new key
 * column. Expected rows come from PostgreSQL on the same data.
 */
public class SymbolKeyInSubQueryTakeoverTest extends AbstractCairoTest {

    private static final String[] INDEX_DDLS = {
            "INDEX",
            "INDEX TYPE POSTING",
            "INDEX TYPE POSTING INCLUDE (c0)",
    };
    private static final String SUB_QUERY = "s2 IN (SELECT CASE WHEN x % 2 = 0 THEN 'aa' ELSE 'bb' END FROM long_sequence(2) ORDER BY 1 LIMIT 2)";
    // predicate on sym -> expected c0 values, in c0 order
    private static final String[][] CASES = {
            {"sym = 's1'", "1,7,12"},
            {"sym IS NULL", "4,10"},
            {"sym IN ('s1', 's2')", "1,2,7,8,12"},
            {"sym != 's1'", "2,3,4,5,6,8,9,10"},
            {"sym NOT IN ('s1')", "2,3,4,5,6,8,9,10"},
            {"sym IS NOT NULL", "1,2,3,5,6,7,8,9,12"},
    };

    @Test
    public void testKeyPredicateTakesOverFromInSubQuery() throws Exception {
        assertMemoryLeak(() -> {
            for (String indexDdl : INDEX_DDLS) {
                execute("CREATE TABLE t (sym SYMBOL " + indexDdl + ", s2 SYMBOL " + indexDdl + ", c0 LONG, ts TIMESTAMP) TIMESTAMP(ts) PARTITION BY DAY");
                execute("""
                        INSERT INTO t VALUES
                            ('s1', 'aa', 1, '2024-01-01T00:00:00Z'), ('s2', 'bb', 2, '2024-01-01T01:00:00Z'),
                            ('s3', 'aa', 3, '2024-01-01T02:00:00Z'), (NULL, 'bb', 4, '2024-01-01T03:00:00Z'),
                            ('5', 'aa', 5, '2024-01-01T04:00:00Z'), ('-5', 'bb', 6, '2024-01-01T05:00:00Z'),
                            ('s1', 'bb', 7, '2024-01-02T00:00:00Z'), ('s2', 'aa', 8, '2024-01-02T01:00:00Z'),
                            ('s3', 'bb', 9, '2024-01-02T02:00:00Z'), (NULL, 'aa', 10, '2024-01-02T03:00:00Z'),
                            ('s2', NULL, 11, '2024-01-02T04:00:00Z'), ('s1', 'aa', 12, '2024-01-02T05:00:00Z')
                        """);
                for (String[] c : CASES) {
                    final String expected = "c0\n" + c[1].replace(',', '\n') + "\n";
                    assertQuery("SELECT c0 FROM t WHERE " + c[0] + " AND " + SUB_QUERY + " ORDER BY c0")
                            .noLeakCheck()
                            .sizeMayVary()
                            .returns(expected);
                    assertQuery("SELECT c0 FROM t WHERE " + SUB_QUERY + " AND " + c[0] + " ORDER BY c0")
                            .noLeakCheck()
                            .sizeMayVary()
                            .returns(expected);
                }
                execute("DROP TABLE t");
            }
        });
    }
}
