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

import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_DISPOSITION;
import static io.netty.handler.codec.http.HttpMethod.GET;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static local.mylan.transport.http.stream.StreamDispatcher.BIN;
import static local.mylan.transport.http.stream.StreamDispatcher.DOWNLOAD;
import static local.mylan.transport.http.utils.HttpTestUtils.assertResponse;
import static local.mylan.transport.http.utils.HttpTestUtils.executeRequest;
import static local.mylan.transport.http.utils.HttpTestUtils.httpRequest;
import static local.mylan.transport.http.utils.HttpTestUtils.setupChannel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doReturn;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpResponseStatus;
import java.io.ByteArrayInputStream;
import local.mylan.transport.api.UserContext;
import local.mylan.transport.api.streams.StreamSource;
import local.mylan.transport.api.streams.StreamSourceProvider;
import local.mylan.transport.spi.SimpleUserContext;
import org.junit.jupiter.api.BeforeEach;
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
    private static final String FILENAME_UTF16 = "\u0442\u0435\u0441\u0442.bin";
    private static final String FILENAME_UTF8 = new String(FILENAME_UTF16.getBytes(UTF_8), US_ASCII);
    private static final String FILE_CONTENT = "file-content";

    @Mock
    StreamSource source;
    @Mock
    StreamSourceProvider provider;

    StreamDispatcher dispatcher;
    EmbeddedChannel channel;

    @BeforeEach
    void beforeEach() {
        doReturn(source).when(provider).getStreamSource(STREAM_SOURCE_ID, USER_ID);
        dispatcher = new StreamDispatcher(CONTEXT_PATH, provider);
        channel = setupChannel(dispatcher, USER_CTX);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void binStream(final boolean download) throws Exception {
        final var bytes = FILE_CONTENT.getBytes(US_ASCII);
        doReturn(new ByteArrayInputStream(bytes)).when(source).getInputStream();
        doReturn(FILENAME_UTF16).when(source).filename();
        doReturn((long) bytes.length).when(source).length();

        final var uri = URI_FORMAT.formatted(BIN) + (download ? '?' + DOWNLOAD : "");
        final var response = executeRequest(channel, httpRequest(GET, uri));
        assertResponse(response, HttpResponseStatus.OK,
            HttpHeaderValues.APPLICATION_OCTET_STREAM.toString(), bytes);
        if (download) {
            final var expected = "attachment; filename*=UTF-8''" + FILENAME_UTF8;
            assertEquals(expected, response.headers().get(CONTENT_DISPOSITION));
        }else{
            assertNull(response.headers().get(CONTENT_DISPOSITION));
        }
    }
}
