package net.minecraft.server;

import java.net.InetSocketAddress;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.network.PaperLegacyStatusClient;
import com.destroystokyo.paper.network.PaperNetworkClient;

import com.google.common.base.Charsets;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

public class LegacyPingHandler extends ChannelInboundHandlerAdapter {
	private ServerConnection b;

	public LegacyPingHandler(ServerConnection var1) {
		this.b = var1;
	}

	@Override
	public void channelRead(ChannelHandlerContext var1, Object var2) throws Exception {
		ByteBuf var3 = (ByteBuf) var2;
		var3.markReaderIndex();
		boolean var4 = true;
		try {
			if (var3.readUnsignedByte() == 254) {
				InetSocketAddress var5 = (InetSocketAddress) var1.channel().remoteAddress();
				MinecraftServer var6 = this.b.d();
				int protocol;
				InetSocketAddress virtualHost = null;
				switch (var3.readableBytes()) {
				case 0:
					protocol = 39;
					break;
				case 1:
					if (var3.readUnsignedByte() != 1) {
						return;
					}
					protocol = 61;
					break;
				default:
					if (var3.readUnsignedByte() != 1 || var3.readUnsignedByte() != 250) {
						return;
					}
					String channel = var3.readCharSequence(var3.readUnsignedShort() * 2, Charsets.UTF_16BE).toString();
					if (!"MC|PingHost".equals(channel) || var3.readUnsignedShort() != var3.readableBytes()) {
						return;
					}
					protocol = var3.readUnsignedByte();
					String host = var3.readCharSequence(var3.readUnsignedShort() * 2, Charsets.UTF_16BE).toString();
					int port = var3.readInt();
					if (protocol < 73 || port < 0 || port > 65535 || var3.isReadable()) {
						return;
					}
					virtualHost = PaperNetworkClient.prepareVirtualHost(host, port);
				}

				PaperServerListPingEvent event = PaperLegacyStatusClient.processRequest(var6, var5, protocol, virtualHost);
				if (event == null) {
					var1.close();
				} else {
					String reply = protocol == 39
							? String.format("%s§%d§%d", PaperLegacyStatusClient.getUnformattedMotd(event), event.getNumPlayers(), event.getMaxPlayers())
							: String.format("§1\u0000%d\u0000%s\u0000%s\u0000%d\u0000%d", event.getProtocolVersion(),
									event.getVersion(), PaperLegacyStatusClient.getMotd(event), event.getNumPlayers(), event.getMaxPlayers());
					this.a(var1, this.a(reply));
				}

				var3.release();
				var4 = false;
				return;
			}
		} catch (RuntimeException var21) {
			return;
		} finally {
			if (var4) {
				var3.resetReaderIndex();
				var1.channel().pipeline().remove("legacy_query");
				var1.fireChannelRead(var2);
			}

		}

	}

	private void a(ChannelHandlerContext var1, ByteBuf var2) {
		var1.pipeline().firstContext().writeAndFlush(var2).addListener(ChannelFutureListener.CLOSE);
	}

	private ByteBuf a(String var1) {
		ByteBuf var2 = Unpooled.buffer();
		var2.writeByte(255);
		char[] var3 = var1.toCharArray();
		var2.writeShort(var3.length);
		char[] var4 = var3;
		int var5 = var3.length;

		for (int var6 = 0; var6 < var5; ++var6) {
			char var7 = var4[var6];
			var2.writeChar(var7);
		}
		return var2;
	}
}