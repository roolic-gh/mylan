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
package local.mylan.transport.http.utils;

import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_RANGE;
import static io.netty.handler.codec.http.HttpHeaderNames.TRANSFER_ENCODING;
import static io.netty.handler.codec.http.HttpHeaderValues.CHUNKED;
import static io.netty.handler.codec.http.HttpResponseStatus.OK;
import static io.netty.handler.codec.http.HttpResponseStatus.PARTIAL_CONTENT;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultHttpResponse;
import io.netty.handler.codec.http.HttpChunkedInput;
import io.netty.handler.codec.http.HttpHeaders;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.stream.ChunkedInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StreamUtils {
    private static final Logger LOG = LoggerFactory.getLogger(StreamUtils.class);

    private StreamUtils() {
        // utility class
    }

    public static void startChunkedOutput(final ChannelHandlerContext channelCtx, final HttpVersion version,
        final HttpHeaders headers, final ChunkedInput<ByteBuf> input, final String identifier){

        final var status = headers.contains(CONTENT_RANGE) ? PARTIAL_CONTENT : OK;
        final var responseHeaders = new DefaultHttpResponse(version, status, headers);
        responseHeaders.headers().set(TRANSFER_ENCODING, CHUNKED);
        final var chunkedInput = new HttpChunkedInput(input);
        channelCtx.write(responseHeaders);
        sendNextChunk(channelCtx, chunkedInput, identifier, 0);
    }

    private static void sendNextChunk(final ChannelHandlerContext channelCtx, final HttpChunkedInput chunkedInput,
        final String identifier, int chunkCount) {
        try {
            final var nextChunk = chunkedInput.readChunk(channelCtx.alloc());
            if (nextChunk == null) {
                LOG.debug("Chunked transfer completed for resource {} ({} chunks sent).", identifier, chunkCount);
                chunkedInput.close();
            } else {
                LOG.trace("Sending chunk {} for resource {}", chunkCount, identifier);
                channelCtx.writeAndFlush(nextChunk).addListener(future -> {
                    if (future.isSuccess()) {
                        sendNextChunk(channelCtx, chunkedInput, identifier, chunkCount + 1);
                    } else {
                        LOG.error("Sending chunk failed for resource {}", identifier, future.cause());
                        chunkedInput.close();
                    }
                });
            }
        } catch (Exception e) {
            LOG.error("Exception processing chunk for resource {}", identifier, e);
        }
    }
}
