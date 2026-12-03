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
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH;
import static io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE;
import static io.netty.handler.codec.http.HttpHeaderValues.APPLICATION_OCTET_STREAM;
import static io.netty.handler.codec.http.HttpResponseStatus.OK;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static local.mylan.transport.api.UserContext.userIdFrom;
import static local.mylan.transport.http.utils.ResponseUtils.allowResponse;
import static local.mylan.transport.http.utils.ResponseUtils.notFoundResponse;
import static local.mylan.transport.http.utils.ResponseUtils.responseWithContent;
import static local.mylan.transport.http.utils.ResponseUtils.unsupportedMethodResponse;
import static local.mylan.transport.http.utils.StreamUtils.startChunkedOutput;

import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.DefaultHttpHeaders;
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
    private static final String ALLOWED_METHODS = "GET, OPTIONS";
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
            case "GET" -> handleStream(ctx);
            default -> ctx.sendResponse(unsupportedMethodResponse(ctx.protocolVersion()));
        }
        return true;
    }

    private void handleStream(final RequestContext ctx) {
        LOG.debug("Dispatching stream request {}", ctx.contextPath());
        final var matcher = PATH_PATTERN.matcher(ctx.contextPath());
        final var request = matcher.matches()
            ? new StreamRequest(matcher.group(1), matcher.group(2)) : BAD_REQUEST;
        switch (request.type()) {
            case BIN -> streamBinary(ctx, request.sourceId());
            default -> ctx.sendResponse(notFoundResponse(ctx.protocolVersion()));
        }
    }

    private void streamBinary(final RequestContext ctx, final String sourceId) {
        final var source = streamSourceProvider.getStreamSource(sourceId, userIdFrom(ctx.userContext()));
        final var guessMediaType = URLConnection.guessContentTypeFromName(source.filename());
        final var mediaType = guessMediaType == null ? APPLICATION_OCTET_STREAM : guessMediaType;

        final var headers = new DefaultHttpHeaders();
        headers.set(CONTENT_TYPE, mediaType).set(CONTENT_LENGTH, source.length());
        if (ctx.requestParameters().containsKey(DOWNLOAD)) {
            final String encodedName = new String(source.filename().getBytes(UTF_8), US_ASCII);
            headers.set(CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName);
        }
        try {
            final var input = source.getInputStream();
            final var channelCtx = ctx.channelHandlerContext();
            final var identifier = "***/" + source.filename();
            LOG.debug("Starting binary stream for {}", identifier);
            if (source.length() <= CHUNK_SIZE) {
                // send as single piece
                final var length = (int) source.length();

                final var buf = channelCtx.alloc().buffer((int) source.length());
                buf.writeBytes(input, length);
                final var response = new DefaultFullHttpResponse(ctx.protocolVersion(), OK, buf);
                response.headers().set(headers);
                ctx.sendResponse(responseWithContent(ctx.protocolVersion(), headers, buf));
            } else {
                // send as chunk sequence
                startChunkedOutput(channelCtx, ctx.protocolVersion(), headers, input, CHUNK_SIZE, identifier);
            }

        } catch (IOException e) {
            throw new IllegalStateException("Error reading resource", e);
        }
    }

    private record StreamRequest(String type, String sourceId) {
    }
}
