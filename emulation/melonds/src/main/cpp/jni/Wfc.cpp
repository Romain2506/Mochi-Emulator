#include <arpa/inet.h>
#include <poll.h>
#include <chrono>
#include <array>
#include <cstring>
#include <deque>
#include <vector>
#include <jni.h>
#include "Platform.h"
#include <libslirp.h>

namespace {
Slirp* network = nullptr;
SlirpCb callbacks{};
std::deque<std::vector<uint8_t>> frames;
std::vector<pollfd> sockets;
bool enabled = false;

slirp_ssize_t receive(const void* packet, size_t length, void*) {
    if (length < 14 || length > 1514 || frames.size() >= 64) return -1;
    auto bytes = static_cast<const uint8_t*>(packet);
    frames.emplace_back(bytes, bytes + length);
    return length;
}

int addSocket(slirp_os_socket fd, int events, void*) {
    short mask = 0;
    if (events & SLIRP_POLL_IN) mask |= POLLIN;
    if (events & SLIRP_POLL_OUT) mask |= POLLOUT;
    if (events & SLIRP_POLL_PRI) mask |= POLLPRI;
    sockets.push_back({fd, mask, 0});
    return static_cast<int>(sockets.size() - 1);
}

int ready(int index, void*) {
    if (index < 0 || static_cast<size_t>(index) >= sockets.size()) return SLIRP_POLL_ERR;
    short mask = sockets[index].revents;
    int result = 0;
    if (mask & POLLIN) result |= SLIRP_POLL_IN;
    if (mask & POLLOUT) result |= SLIRP_POLL_OUT;
    if (mask & POLLPRI) result |= SLIRP_POLL_PRI;
    if (mask & (POLLERR | POLLNVAL)) result |= SLIRP_POLL_ERR;
    if (mask & POLLHUP) result |= SLIRP_POLL_HUP;
    return result;
}

// Accept IPv4 TCP/UDP to public addresses and local DHCP/ARP only.
bool allowed(const uint8_t* p, int len) {
    if (!p || len < 14 || len > 1514 || p[12] != 8) return false;
    if (p[13] == 6) return len >= 42 && p[18] == 6 && p[19] == 4;
    if (p[13] || len < 42 || p[14] != 0x45 || (p[20] & 0x3f) || p[21]) return false;
    int size = 256 * p[16] + p[17];
    if (size + 14 > len || size < 28) return false;
    if (p[23] == 6) {
        if (size < 40 || (p[46] >> 4) < 5 || 20 + (p[46] >> 4) * 4 > size) return false;
    } else if (p[23] == 17) {
        if (256 * p[38] + p[39] != size - 20) return false;
        if (p[36] == 0 && p[37] == 67) return p[34] == 0 && p[35] == 68;
    } else return false;
    auto a = p[30], b = p[31];
    return a && a != 10 && a != 127 && a < 224 && !(a == 169 && b == 254) &&
        !(a == 192 && b == 168) && !(a == 172 && b >= 16 && b <= 31) &&
        !(a == 100 && b >= 64 && b < 128) && !(a == 198 && (b == 18 || b == 19));
}
}

namespace Platform {
std::string wifiDirectory;
uint32_t wifiIdentity;
void enableWifi(bool online) { enabled = online; }

void LAN_DeInit() {
    if (network) slirp_cleanup(network);
    network = nullptr;
    sockets.clear();
    frames.clear();
}

bool LAN_Init() {
    LAN_DeInit();
    if (!enabled) return false;
    callbacks.send_packet = receive;
    callbacks.guest_error = [](const char*, void*) {};
    callbacks.clock_get_ns = [](void*) -> int64_t {
        return std::chrono::duration_cast<std::chrono::nanoseconds>(
            std::chrono::steady_clock::now().time_since_epoch()).count();
    };
    callbacks.register_poll_socket = [](slirp_os_socket, void*) {};
    callbacks.unregister_poll_socket = callbacks.register_poll_socket;
    callbacks.notify = [](void*) {};
    SlirpConfig config{};
    config.version = 6;
    config.in_enabled = true;
    config.disable_host_loopback = true;
    config.disable_dns = true; // advertise the community resolver directly via DHCP
    config.vnetwork.s_addr = inet_addr("10.0.2.0");
    config.vnetmask.s_addr = inet_addr("255.255.255.0");
    config.vhost.s_addr = inet_addr("10.0.2.2");
    config.vdhcp_start.s_addr = inet_addr("10.0.2.15");
    config.vnameserver.s_addr = inet_addr("178.62.43.212");
    network = slirp_new(&config, &callbacks, nullptr);
    return network != nullptr;
}

int LAN_SendPacket(u8* data, int len) {
    if (!network || !allowed(data, len)) return 0;
    slirp_input(network, data, len);
    return len;
}

int LAN_RecvPacket(u8* data) {
    if (!network || !data) return 0;
    if (frames.empty()) {
        sockets.clear();
        uint32_t timeout = 0;
        slirp_pollfds_fill_socket(network, &timeout, addSocket, nullptr);
        int result = poll(sockets.data(), sockets.size(), 0);
        slirp_pollfds_poll(network, result < 0, ready, nullptr);
    }
    if (frames.empty()) return 0;
    int length = static_cast<int>(frames.front().size());
    memcpy(data, frames.front().data(), length);
    frames.pop_front();
    return length;
}
}
