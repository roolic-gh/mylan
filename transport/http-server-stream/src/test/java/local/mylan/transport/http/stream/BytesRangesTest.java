/*
 * Copyright 2026 Ruslan Kashapov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package local.mylan.transport.http.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

public class BytesRangesTest {

    @ParameterizedTest
    @MethodSource
    void fromHeaderValue(final int totalBytes, final String headerValue, boolean valid, final BytesRanges expected) {
        final var ranges = BytesRanges.fromHeaderValue(headerValue, totalBytes);
        assertEquals(expected, ranges);
        assertEquals(valid, ranges.isValid());
    }

    private static Stream<Arguments> fromHeaderValue() {
        return Stream.of(
            Arguments.of(1000, "bytes=0-499, 800-899, -500", true,
                new BytesRanges(List.of(
                    new BytesRange(0, 499, 1000),
                    new BytesRange(800, 899, 1000),
                    new BytesRange(500, 999, 1000)))),
            Arguments.of(100, "bytes=20-", true, new BytesRanges(List.of(new BytesRange(20, 99, 100)))),
            Arguments.of(100, null, true, new BytesRanges(List.of(new BytesRange(0, 99, 100)))),
            Arguments.of(100, "bytes=-", false, new BytesRanges(List.of())),
            Arguments.of(100, "bytes=50-, 60-59, -200", false,
                new BytesRanges(List.of(
                    new BytesRange(50, 99, 100),
                    new BytesRange(60, 59, 100),
                    new BytesRange(-100, 99, 100))))
        );
    }
}
