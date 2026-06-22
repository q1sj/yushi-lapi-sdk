package com.uni.threads;

import com.xsy.yushi.lapi.config.YuShiLapiConfig;
import com.xsy.yushi.lapi.config.YuShiLapiConfigs;
import com.xsy.yushi.lapi.handle.YuShiSDKMessageHandler;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
public class ListenThread extends Thread {
	private volatile boolean isCancle = false;
	private final int port;
	private final List<YuShiSDKMessageHandler> handlers;
	private final YuShiLapiConfigs configs;

	public ListenThread(int port, List<YuShiSDKMessageHandler> handlers, YuShiLapiConfigs configs) {
		super("yushi-lapi-listen-" + port);
		setDaemon(true);
		this.port = port;
		this.handlers = handlers;
		this.configs = configs;
	}

	/**
	 * demo接收告警的方式只是简单开启一个tcp socket接收数据
	 * 实际上设备推送的是HTTP报文，可以考虑开启一个HTTP服务端去接收告警
	 */
	public void run() {
		try (ServerSocket serverSocket = new ServerSocket(port)) {
			log.info("正在监听端口...{}", port);
			while (!isCancle) {
				try (Socket socket = serverSocket.accept()) {
					// 接受告警数据
					String[] requestInfoArr = processAlarmRequest(socket);
					String url = requestInfoArr[0];
					String requestJson = requestInfoArr[1];
					List<YuShiLapiConfig> matchedConfigs = findMatchedConfigs(socket);
					for (YuShiLapiConfig config : matchedConfigs) {
						config.markDataReceived();
					}
					log.info("received alarm from {}, url:{}", socket.getInetAddress(), url);
					for (YuShiSDKMessageHandler handler : handlers) {
						if (!Objects.equals(handler.supportUri(), url)) {
							continue;
						}
						for (YuShiLapiConfig config : matchedConfigs) {
							handler.handle(config, requestJson);
						}
					}
				} catch (Exception e) {
					log.error(e.getMessage(), e);
				}
			}
		} catch (Exception e) {
			log.error(e.getMessage(), e);
		}
	}

	public void stopListen() {
		this.isCancle = true;
	}

	private List<YuShiLapiConfig> findMatchedConfigs(Socket socket) {
		String deviceIp = socket.getInetAddress().toString().replace("/", "");
		List<YuShiLapiConfig> matchedConfigs = new ArrayList<>();
		for (YuShiLapiConfig config : configs.getLapi()) {
			if (Objects.equals(config.getIp(), deviceIp)) {
				matchedConfigs.add(config);
			}
		}
		return matchedConfigs;
	}

	private String[] processAlarmRequest(Socket socket) throws IOException {
		BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
		String line = reader.readLine();
		String url = line.split(" ")[1];
		int contentLength = 0;
		StringBuilder sb = new StringBuilder();

		while ((line = reader.readLine()) != null) {
			if (line.trim().isEmpty()) {
				// 空行表示请求头结束
				break;
			}
			if (line.toLowerCase().startsWith("content-length")) {
				contentLength = Integer.parseInt(line.split(":")[1].trim());
			}
		}
		if (contentLength == 0) {
			socket.close();
			return new String[]{url, sb.toString()};
		}
		char[] buffer = new char[contentLength];
		int offSet = 0;
		while (offSet < contentLength) {
			int bytesRead = reader.read(buffer, offSet, contentLength - offSet);
			if (bytesRead == -1) {
				break; // 如果 reader.read 返回 -1，表示没有更多数据可读，循环会终止
			}
			offSet += bytesRead;
		}

		sb.append(buffer, 0, offSet);
		socket.close();

		return new String[]{url, sb.toString()};
	}
}
