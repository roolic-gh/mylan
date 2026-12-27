/*
 * Copyright 2025 Ruslan Kashapov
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
package local.mylan.transport.http;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollChannelOption;
import io.netty.channel.epoll.EpollIoHandler;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioChannelOption;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.HttpServerKeepAliveHandler;
import io.netty.handler.ssl.SslContext;
import io.netty.util.concurrent.DefaultThreadFactory;
import java.nio.file.Path;
import jdk.net.ExtendedSocketOptions;
import local.mylan.common.utils.ConfUtils;
import local.mylan.transport.api.RequestDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HttpServer {
    private static final Logger LOG = LoggerFactory.getLogger(HttpServer.class);

    private final HttpServerConfig config;
    private final SslContext sslContext;
    private final RequestDispatcher dispatcher;
    private EventLoopGroup parrentGroup;
    private EventLoopGroup childGroup;

    public HttpServer(final Path confDir, final RequestDispatcher dispatcher) {
        config = ConfUtils.loadConfiguration(HttpServerConfig.class, confDir);
        sslContext = TlsUtils.buildSslContext(confDir, config);
        this.dispatcher = dispatcher;
    }

    public void start() {
        final var bootstrap = new ServerBootstrap();

        if (Epoll.isAvailable()) {
            parrentGroup = new MultiThreadIoEventLoopGroup(config.parentGroupThreads(),
                new DefaultThreadFactory(config.parentGroupName()), EpollIoHandler.newFactory());
            childGroup = new MultiThreadIoEventLoopGroup(config.childGroupThreads(),
                new DefaultThreadFactory(config.childGroupName()), EpollIoHandler.newFactory());
            bootstrap.channel(EpollServerSocketChannel.class);
            if (config.tcpKeepAliveEnabled()) {
                bootstrap.childOption(ChannelOption.SO_KEEPALIVE, Boolean.TRUE);
                bootstrap.childOption(EpollChannelOption.TCP_KEEPIDLE, config.tcpKeepAliveIdleTime());
                bootstrap.childOption(EpollChannelOption.TCP_KEEPCNT, config.tcpKeepAliveRetransmissionCount());
                bootstrap.childOption(EpollChannelOption.TCP_KEEPINTVL, config.tcpKeepAliveRetransmissionInterval());
            }
        } else {
            parrentGroup = new MultiThreadIoEventLoopGroup(config.parentGroupThreads(),
                new DefaultThreadFactory(config.parentGroupName()), NioIoHandler.newFactory());
            childGroup = new MultiThreadIoEventLoopGroup(config.childGroupThreads(),
                new DefaultThreadFactory(config.childGroupName()), NioIoHandler.newFactory());
            bootstrap.channel(NioServerSocketChannel.class);
            if (config.tcpKeepAliveEnabled()) {
                bootstrap.childOption(ChannelOption.SO_KEEPALIVE, Boolean.TRUE);
                bootstrap.childOption(NioChannelOption.of(ExtendedSocketOptions.TCP_KEEPIDLE),
                    config.tcpKeepAliveIdleTime());
                bootstrap.childOption(NioChannelOption.of(ExtendedSocketOptions.TCP_KEEPCOUNT),
                    config.tcpKeepAliveRetransmissionCount());
                bootstrap.childOption(NioChannelOption.of(ExtendedSocketOptions.TCP_KEEPINTERVAL),
                    config.tcpKeepAliveRetransmissionInterval());
            }
        }
        bootstrap.group(parrentGroup, childGroup);
        bootstrap.option(ChannelOption.SO_BACKLOG, config.backlogSize());
        bootstrap.childHandler(channelInitializer(sslContext, dispatcher, config.maxContentLength()));
        final int bindPort = sslContext != null ? config.tlsPort() : config.tcpPort();
        bootstrap.bind(bindPort);
        LOG.info("HTTP server started at port {}", bindPort);
    }

    public void stop() {
        LOG.info("Shutting douwn HTTP server");
        if (childGroup != null) {
            childGroup.shutdownGracefully();
        }
        if (parrentGroup != null) {
            parrentGroup.shutdownGracefully();
        }
    }

    private static ChannelHandler channelInitializer(final SslContext sslContext, final RequestDispatcher dispatcher,
            final int maxContentLength) {
        return new ChannelInitializer<Channel>() {
            @Override
            protected void initChannel(final Channel channel) throws Exception {
                if (sslContext != null) {
                    channel.pipeline().addLast(sslContext.newHandler(channel.alloc()));
                }
                channel.pipeline().addLast(
                    new HttpServerCodec(),
                    new HttpObjectAggregator(maxContentLength),
                    new HttpServerKeepAliveHandler(),
                    new DispatcherHandler(dispatcher)
                );
            }
        };
    }
}
