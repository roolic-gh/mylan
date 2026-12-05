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

import static java.lang.Long.parseLong;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public record BytesRanges(List<BytesRange> ranges) {

    private static final Pattern GROUPS_RE = Pattern.compile(",\\s*");
    private static final Pattern RANGE_RE = Pattern.compile("(\\d+)?-(\\d+)?");

    public int numberOfRanges() {
        return ranges.size();
    }

    public boolean isValid() {
        if (ranges.isEmpty()) {
            return false;
        }
        for (var range : ranges) {
            if (!range.isValid()) {
                return false;
            }
        }
        return true;
    }

    static BytesRanges fromHeaderValue(final String header, final long totalBytes) {
        if (header != null && header.startsWith("bytes=")) {
            final var groups = GROUPS_RE.split(header.substring(6));
            final var ranges = new ArrayList<BytesRange>();
            for (var group : groups) {
                final var matcher = RANGE_RE.matcher(group);
                if (matcher.matches()) {
                    final var start = matcher.group(1);
                    final var end = matcher.group(2);
                    if (start != null && end != null) {
                        ranges.add(new BytesRange(parseLong(start), parseLong(end), totalBytes));
                    } else if (start != null && end == null) {
                        ranges.add(new BytesRange(parseLong(start), totalBytes - 1, totalBytes));
                    } else if (start == null && end != null) {
                        ranges.add(new BytesRange(totalBytes - parseLong(end), totalBytes - 1, totalBytes));
                    }
                }
            }
            return new BytesRanges(List.copyOf(ranges));
        }
        // full range
        return new BytesRanges(List.of(new BytesRange(0, totalBytes - 1, totalBytes)));
    }
}
