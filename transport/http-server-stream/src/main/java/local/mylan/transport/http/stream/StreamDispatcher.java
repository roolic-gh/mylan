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
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_RANGE;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE;
import static io.netty.handler.codec.http.HttpHeaderNames.RANGE;
import static io.netty.handler.codec.http.HttpHeaderValues.APPLICATION_OCTET_STREAM;
import static io.netty.handler.codec.http.HttpHeaderValues.BYTES;
import static io.netty.handler.codec.http.HttpResponseStatus.OK;
import static io.netty.handler.codec.http.HttpResponseStatus.PARTIAL_CONTENT;
import static io.netty.handler.codec.http.HttpResponseStatus.REQUESTED_RANGE_NOT_SATISFIABLE;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static local.mylan.transport.api.UserContext.userIdFrom;
import static local.mylan.transport.http.utils.ResponseUtils.allowResponse;
import static local.mylan.transport.http.utils.ResponseUtils.notFoundResponse;
import static local.mylan.transport.http.utils.ResponseUtils.responseWithContent;
import static local.mylan.transport.http.utils.ResponseUtils.simpleResponse;
import static local.mylan.transport.http.utils.ResponseUtils.unsupportedMethodResponse;
import static local.mylan.transport.http.utils.StreamUtils.startChunkedOutput;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.stream.ChunkedStream;
import java.io.IOException;
import java.net.URLConnection;
import java.util.regex.Pattern;
import local.mylan.transport.api.ContextDispatcher;
import local.mylan.transport.api.RequestContext;
import local.mylan.transport.api.streams.StreamSourceProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class StreamDispatcher implements ContextDispatcher {

    private static final Logger LOG = LoggerFactory.getLogger(StreamDispatcher.class);
    private static final String ALLOWED_METHODS = "GET, HEAD, OPTIONS";
    private static final Pattern PATH_PATTERN = Pattern.compile("/(\\w+)/(.+)");
    private static final StreamRequest BAD_REQUEST = new StreamRequest("", "");
    private static final int CHUNK_SIZE = 8192;

    static final String BIN = "bin";
    static final String DOWNLOAD = "download";

    private final String contextPath;
    private final StreamSourceProvider streamSourceProvider;

    public StreamDispatcher(final String contextPath, StreamSourceProvider streamSourceProvider) {
        this.contextPath = contextPath;
        this.streamSourceProvider = streamSourceProvider;
    }

    @Override
    public String contextPath() {
        return contextPath;
    }

    @Override
    public boolean dispatch(final RequestContext ctx) {
        switch (ctx.method().name()) {
            case "OPTIONS" -> ctx.sendResponse(allowResponse(ctx.protocolVersion(), ALLOWED_METHODS));
            case "HEAD" -> handleStream(ctx, true);
            case "GET" -> handleStream(ctx, false);
            default -> ctx.sendResponse(unsupportedMethodResponse(ctx.protocolVersion()));
        }
        return true;
    }

    private void handleStream(final RequestContext ctx, final boolean headOnly) {
        LOG.debug("Dispatching stream request {}", ctx.contextPath());
        final var matcher = PATH_PATTERN.matcher(ctx.contextPath());
        final var request = matcher.matches()
            ? new StreamRequest(matcher.group(1), matcher.group(2)) : BAD_REQUEST;
        switch (request.type()) {
            case BIN -> streamBinary(ctx, request.sourceId(), headOnly);
            default -> ctx.sendResponse(notFoundResponse(ctx.protocolVersion()));
        }
    }

    private void streamBinary(final RequestContext ctx, final String sourceId, final boolean headOnly) {
        final var source = streamSourceProvider.getStreamSource(sourceId, userIdFrom(ctx.userContext()));
        final var headers = new DefaultHttpHeaders().set(ACCEPT_RANGES, BYTES);

        // check range
        final var ranges = BytesRanges.fromHeaderValue(ctx.headers().get(RANGE), source.length());
        if (!ranges.isValid()) {
            ctx.sendResponse(
                simpleResponse(ctx.protocolVersion(), REQUESTED_RANGE_NOT_SATISFIABLE, headers));
            return;
        }
        if (ranges.numberOfRanges() != 1) {
            ctx.sendResponse(
                responseWithContent(ctx.protocolVersion(), REQUESTED_RANGE_NOT_SATISFIABLE, headers,
                    Unpooled.wrappedBuffer("Multipart range is not supported".getBytes(US_ASCII)))
            );
            return;
        }
        final var range = ranges.ranges().getFirst();
        final var isFullRange = range.isFullRange();
        final var length = range.length();

        final var guessMediaType = URLConnection.guessContentTypeFromName(source.filename());
        final var mediaType = guessMediaType == null ? APPLICATION_OCTET_STREAM : guessMediaType;
        headers.set(CONTENT_TYPE, mediaType).set(CONTENT_LENGTH, length);
        if (!isFullRange) {
            headers.set(CONTENT_RANGE, range.toHeaderValue());
        }
        if (ctx.requestParameters().containsKey(DOWNLOAD)) {
            final String encodedName = new String(source.filename().getBytes(UTF_8), US_ASCII);
            headers.set(CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName);
        }
        final var status = isFullRange ? OK : PARTIAL_CONTENT;
        if (headOnly) {
            ctx.sendResponse(simpleResponse(ctx.protocolVersion(), status, headers));
            return;
        }
        try {
            final var input = source.getInputStream();
            if(range.startIndex() >0){
                input.skip(range.startIndex());
            }
            final var channelCtx = ctx.channelHandlerContext();
            final var identifier = "***/" + source.filename();
            LOG.debug("Starting binary stream for {}", identifier);

            if (length <= CHUNK_SIZE) {
                // send as single piece
                final var buf = channelCtx.alloc().buffer((int)length);
                buf.writeBytes(input, (int) length);
                ctx.sendResponse(responseWithContent(ctx.protocolVersion(), status, headers, buf));
            } else {
                // send as chunk sequence
                final var chunkedInput = isFullRange
                    ? new ChunkedStream(input, CHUNK_SIZE) :  new LimitedChunkedStream(input, CHUNK_SIZE, length);
                startChunkedOutput(channelCtx, ctx.protocolVersion(), headers, chunkedInput, identifier);
            }

        } catch (IOException e) {
            throw new IllegalStateException("Error reading resource", e);
        }
    }

    private record StreamRequest(String type, String sourceId) {
    }
}
