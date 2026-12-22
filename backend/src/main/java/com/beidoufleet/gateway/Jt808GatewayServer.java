package com.beidoufleet.gateway;

import com.beidoufleet.protocol.Jt808Codec;
import com.beidoufleet.protocol.Jt808LocationDecoder;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.jt808.gateway-enabled", havingValue = "true")
public class Jt808GatewayServer {

    private static final Logger log = LoggerFactory.getLogger(Jt808GatewayServer.class);

    private final Jt808Codec codec;
    private final Jt808LocationDecoder locationDecoder;
    private final PositionIngestService ingestService;
    private final int port;
    private final int idleTimeoutSeconds;
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;

    public Jt808GatewayServer(
            Jt808Codec codec,
            Jt808LocationDecoder locationDecoder,
            PositionIngestService ingestService,
            @Value("${app.jt808.port}") int port,
            @Value("${app.jt808.idle-timeout-seconds:180}") int idleTimeoutSeconds
    ) {
        this.codec = codec;
        this.locationDecoder = locationDecoder;
        this.ingestService = ingestService;
        this.port = port;
        this.idleTimeoutSeconds = idleTimeoutSeconds;
    }

    @PostConstruct
    public void start() throws InterruptedException {
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();
        ServerBootstrap bootstrap = new ServerBootstrap()
                .group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 256)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel channel) {
                        channel.pipeline()
                                .addLast(new IdleStateHandler(idleTimeoutSeconds, 0, 0, TimeUnit.SECONDS))
                                .addLast(new Jt808ServerFrameDecoder(codec))
                                .addLast(new Jt808ServerHandler(codec, locationDecoder, ingestService));
                    }
                });
        serverChannel = bootstrap.bind(port).sync().channel();
        log.info("JT/T 808 TCP gateway listening on port {}", port);
    }

    @PreDestroy
    public void stop() {
        if (serverChannel != null) {
            serverChannel.close();
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
    }
}
