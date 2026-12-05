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

import static io.netty.handler.codec.http.HttpHeaderNames.ACCEPT_RANGES;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_DISPOSITION;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_RANGE;
import static io.netty.handler.codec.http.HttpHeaderNames.RANGE;
import static io.netty.handler.codec.http.HttpHeaderValues.APPLICATION_OCTET_STREAM;
import static io.netty.handler.codec.http.HttpHeaderValues.BYTES;
import static io.netty.handler.codec.http.HttpMethod.GET;
import static io.netty.handler.codec.http.HttpResponseStatus.OK;
import static io.netty.handler.codec.http.HttpResponseStatus.PARTIAL_CONTENT;
import static io.netty.handler.codec.http.HttpResponseStatus.REQUESTED_RANGE_NOT_SATISFIABLE;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static local.mylan.transport.http.stream.StreamDispatcher.BIN;
import static local.mylan.transport.http.stream.StreamDispatcher.DOWNLOAD;
import static local.mylan.transport.http.utils.HttpTestUtils.assertResponse;
import static local.mylan.transport.http.utils.HttpTestUtils.executeRequest;
import static local.mylan.transport.http.utils.HttpTestUtils.executeRequestReadChunked;
import static local.mylan.transport.http.utils.HttpTestUtils.httpRequest;
import static local.mylan.transport.http.utils.HttpTestUtils.setupChannel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doReturn;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import java.io.ByteArrayInputStream;
import java.io.DataInput;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Random;
import local.mylan.transport.api.UserContext;
import local.mylan.transport.api.streams.StreamSource;
import local.mylan.transport.api.streams.StreamSourceProvider;
import local.mylan.transport.spi.SimpleUserContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StreamDispatcherTest {

    private static final String CONTEXT_PATH = "/test";
    private static final Integer USER_ID = 1001;
    private static final UserContext USER_CTX = new SimpleUserContext(USER_ID, false);

    private static final String STREAM_SOURCE_ID = "stream/source/id";
    private static final String URI_FORMAT = CONTEXT_PATH + "/%s/" + STREAM_SOURCE_ID;
    private static final String BIN_URI = URI_FORMAT.formatted(BIN);

    private static final String FILENAME_UTF16 = "\u0442\u0435\u0441\u0442.bin";
    private static final String ATTACHMENT = "attachment; filename*=UTF-8''"
        + new String(FILENAME_UTF16.getBytes(UTF_8), US_ASCII);
    private static final String OCTET_STREAM = APPLICATION_OCTET_STREAM.toString();
    private static final String FILE_CONTENT = "file-content";

    private static final Random RANDOM = new Random();

    @Mock
    StreamSource source;
    @Mock
    StreamSourceProvider provider;

    StreamDispatcher dispatcher;
    EmbeddedChannel channel;

    @BeforeEach
    void beforeEach() {
        dispatcher = new StreamDispatcher(CONTEXT_PATH, provider);
        channel = setupChannel(dispatcher, USER_CTX);
    }

    private byte[] setupContent(final int length) {
        final var bytes = new byte[length];
        RANDOM.nextBytes(bytes);
        doReturn(new TestStreamSource(bytes)).when(provider).getStreamSource(STREAM_SOURCE_ID, USER_ID);
        return bytes;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void binStream(final boolean download) throws IOException {
        final var bytes = setupContent(1000);
        final var uri = download ? BIN_URI + '?' + DOWNLOAD : BIN_URI;
        final var response = executeRequest(channel, httpRequest(GET, uri));
        assertResponse(response, OK, APPLICATION_OCTET_STREAM.toString(), bytes);
        assertEquals(BYTES.toString(), response.headers().get(ACCEPT_RANGES));
        if (download) {
            assertEquals(ATTACHMENT, response.headers().get(CONTENT_DISPOSITION));
        } else {
            assertNull(response.headers().get(CONTENT_DISPOSITION));
        }
    }

    @Test
    void binStreamChunkedRange() throws Exception {
        final var bytes = setupContent(10_000);

        // full range
        final var response = executeRequestReadChunked(channel, httpRequest(GET, BIN_URI));
        assertResponse(response, OK, OCTET_STREAM, bytes);
        assertEquals(BYTES.toString(), response.headers().get(ACCEPT_RANGES));
        assertNull(response.headers().get(CONTENT_RANGE));

        // first 50 bytes
        assertPartialContentResponse(executeRequest(channel, rangeRequest("bytes=0-49")),
            "bytes 0-49/10000", Arrays.copyOfRange(bytes, 0, 50));
        // last 50 bytes
        assertPartialContentResponse(executeRequest(channel, rangeRequest("bytes=-50")),
            "bytes 9950-9999/10000", Arrays.copyOfRange(bytes, 9950, 10000));
        // from 50 to end
        assertPartialContentResponse(executeRequestReadChunked(channel, rangeRequest("bytes=50-")),
            "bytes 50-9999/10000", Arrays.copyOfRange(bytes, 50, 10000));
        // from 50 to 9949 inclusive
        assertPartialContentResponse(executeRequestReadChunked(channel, rangeRequest("bytes=50-9949")),
            "bytes 50-9949/10000", Arrays.copyOfRange(bytes, 50, 9950));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bytes=200-", "bytes=-200", "bytes=40-30" ,"bytes=10-20, 30-40"})
    void binStreamRangeError(String rangeHead) {
        setupContent(100);
        assertResponse(executeRequest(channel, rangeRequest(rangeHead)), REQUESTED_RANGE_NOT_SATISFIABLE);
    }

    private static FullHttpRequest rangeRequest(final String range) {
        final var request = httpRequest(GET, BIN_URI);
        request.headers().set(RANGE, range);
        return request;
    }

    private static void assertPartialContentResponse(final FullHttpResponse response, final String contentRange,
        final byte[] content) {

        assertResponse(response, PARTIAL_CONTENT, OCTET_STREAM, content);
        assertEquals(BYTES.toString(), response.headers().get(ACCEPT_RANGES));
        assertEquals(contentRange, response.headers().get(CONTENT_RANGE));
    }

    private record TestStreamSource(byte[] bytes) implements StreamSource {
        @Override
        public String filename() {
            return FILENAME_UTF16;
        }

        @Override
        public long length() {
            return bytes.length;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            return new ByteArrayInputStream(bytes);
        }

        @Override
        public DataInput getDataInput() throws IOException {
            return null;
        }
    }

}
