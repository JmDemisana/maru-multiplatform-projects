// Lightweight native Windows SMTC bridge for Maru Audio KMP Desktop.
// Compiled in Windows CI with:
//   cl /std:c++20 /EHsc /O2 /MT /DNDEBUG maudio_smtc.cpp /link windowsapp.lib /OUT:maudio-smtc.exe
// Reads newline-delimited commands from stdin ("poll", "play", "pause", "toggle", "next", "previous", "quit")
// and prints one UTF-8 JSON line per command to stdout.

#define NOMINMAX
#include <windows.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Foundation.Collections.h>
#include <winrt/Windows.Media.Control.h>
#include <winrt/Windows.Storage.Streams.h>

#include <algorithm>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <iostream>
#include <string>
#include <vector>

using namespace winrt;
using namespace Windows::Foundation;
using namespace Windows::Media::Control;
using namespace Windows::Storage::Streams;

static std::string to_lower_ascii(std::string s) {
    for (char& c : s) {
        if (c >= 'A' && c <= 'Z') c = static_cast<char>(c - 'A' + 'a');
    }
    return s;
}

static std::string json_escape(const std::string& input) {
    std::string out;
    out.reserve(input.size() + 8);
    for (unsigned char c : input) {
        switch (c) {
            case '\"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\b': out += "\\b"; break;
            case '\f': out += "\\f"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default:
                if (c < 0x20) {
                    char buf[8];
                    std::snprintf(buf, sizeof(buf), "\\u%04x", static_cast<unsigned int>(c));
                    out += buf;
                } else {
                    out.push_back(static_cast<char>(c));
                }
        }
    }
    return out;
}

static std::string base64_encode(const uint8_t* data, size_t len) {
    static const char* kTable = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    std::string out;
    out.reserve(((len + 2) / 3) * 4);
    for (size_t i = 0; i < len; i += 3) {
        uint32_t v = static_cast<uint32_t>(data[i]) << 16;
        if (i + 1 < len) v |= static_cast<uint32_t>(data[i + 1]) << 8;
        if (i + 2 < len) v |= static_cast<uint32_t>(data[i + 2]);
        out.push_back(kTable[(v >> 18) & 0x3F]);
        out.push_back(kTable[(v >> 12) & 0x3F]);
        out.push_back(i + 1 < len ? kTable[(v >> 6) & 0x3F] : '=');
        out.push_back(i + 2 < len ? kTable[v & 0x3F] : '=');
    }
    return out;
}

static bool is_self_session(const GlobalSystemMediaTransportControlsSession& session) {
    try {
        std::string app = to_lower_ascii(winrt::to_string(session.SourceAppUserModelId()));
        return app.find("maudio") != std::string::npos ||
               app.find("maru audio") != std::string::npos ||
               app.find("maruaudio") != std::string::npos;
    } catch (...) {
        return false;
    }
}

static std::string clean_app_name(const std::string& raw) {
    std::string lower = to_lower_ascii(raw);
    if (lower.find("cider") != std::string::npos) return "Cider";
    if (lower.find("applemusic") != std::string::npos || lower.find("apple.music") != std::string::npos) return "Apple Music";
    if (lower.find("spotify") != std::string::npos) return "Spotify";
    if (lower.find("youtube") != std::string::npos) return "YouTube Music";
    if (lower.find("tidal") != std::string::npos) return "Tidal";
    if (lower.find("vlc") != std::string::npos) return "VLC Media Player";
    if (lower.find("foobar") != std::string::npos) return "Foobar2000";
    if (lower.find("musicbee") != std::string::npos) return "MusicBee";
    if (lower.find("itunes") != std::string::npos) return "iTunes";
    if (lower.find("aimp") != std::string::npos) return "AIMP";
    if (lower.find("chrome") != std::string::npos) return "Google Chrome";
    if (lower.find("edg") != std::string::npos) return "Microsoft Edge";
    if (lower.find("firefox") != std::string::npos) return "Firefox";
    if (lower.find("brave") != std::string::npos) return "Brave";
    if (lower.find("opera") != std::string::npos) return "Opera";
    if (lower.find("nanamibrowser") != std::string::npos) return "Nanami Browser";

    std::string clean = raw;
    size_t bang = clean.find('!');
    if (bang != std::string::npos) clean = clean.substr(0, bang);
    size_t under = clean.find('_');
    if (under != std::string::npos) clean = clean.substr(0, under);
    size_t dot = clean.rfind(".exe");
    if (dot != std::string::npos) clean = clean.substr(0, dot);
    return clean;
}

static GlobalSystemMediaTransportControlsSession pick_session(
    const GlobalSystemMediaTransportControlsSessionManager& manager) {
    try {
        auto current = manager.GetCurrentSession();
        if (current && !is_self_session(current)) {
            auto info = current.GetPlaybackInfo();
            if (info && info.PlaybackStatus() == GlobalSystemMediaTransportControlsSessionPlaybackStatus::Playing) {
                return current;
            }
        }
        auto sessions = manager.GetSessions();
        GlobalSystemMediaTransportControlsSession fallback{nullptr};
        if (sessions) {
            uint32_t count = sessions.Size();
            for (uint32_t i = 0; i < count; ++i) {
                auto s = sessions.GetAt(i);
                if (!s || is_self_session(s)) continue;
                auto info = s.GetPlaybackInfo();
                if (info && info.PlaybackStatus() == GlobalSystemMediaTransportControlsSessionPlaybackStatus::Playing) {
                    return s;
                }
                if (!fallback) fallback = s;
            }
        }
        if (current && !is_self_session(current)) return current;
        return fallback;
    } catch (...) {
        return nullptr;
    }
}

static std::string poll_json(const GlobalSystemMediaTransportControlsSessionManager& manager, bool include_thumb) {
    auto session = pick_session(manager);
    if (!session) {
        return "{\"active\":false}";
    }

    try {
        std::string rawApp = winrt::to_string(session.SourceAppUserModelId());
        std::string appName = clean_app_name(rawApp);

        auto playbackInfo = session.GetPlaybackInfo();
        bool isPlaying = playbackInfo &&
            playbackInfo.PlaybackStatus() == GlobalSystemMediaTransportControlsSessionPlaybackStatus::Playing;

        int64_t posMs = 0;
        int64_t durMs = 0;
        try {
            auto timeline = session.GetTimelineProperties();
            if (timeline) {
                int64_t basePosMs = timeline.Position().count() / 10000LL;
                int64_t endMs = timeline.EndTime().count() / 10000LL;
                if (endMs > 0) durMs = endMs;
                if (isPlaying) {
                    auto updatedSys = winrt::clock::to_sys(timeline.LastUpdatedTime());
                    auto elapsed = std::chrono::duration_cast<std::chrono::milliseconds>(
                        std::chrono::system_clock::now() - updatedSys).count();
                    posMs = std::max<int64_t>(0, basePosMs + std::max<int64_t>(0, elapsed));
                    if (durMs > 0 && posMs > durMs) posMs = durMs;
                } else {
                    posMs = std::max<int64_t>(0, basePosMs);
                }
            }
        } catch (...) {}

        auto props = session.TryGetMediaPropertiesAsync().get();
        if (!props) {
            return "{\"active\":false}";
        }

        std::string title = winrt::to_string(props.Title());
        std::string artist = winrt::to_string(props.Artist());
        std::string album = winrt::to_string(props.AlbumTitle());
        if (artist.empty()) {
            artist = winrt::to_string(props.AlbumArtist());
        }

        std::string thumbB64;
        if (include_thumb) {
            try {
                auto thumb = props.Thumbnail();
                if (thumb) {
                    auto stream = thumb.OpenReadAsync().get();
                    uint64_t sz = stream ? stream.Size() : 0;
                    if (sz > 0 && sz <= 4 * 1024 * 1024) {
                        DataReader reader(stream);
                        uint32_t loaded = reader.LoadAsync(static_cast<uint32_t>(sz)).get();
                        if (loaded > 0) {
                            std::vector<uint8_t> bytes(loaded);
                            reader.ReadBytes(winrt::array_view<uint8_t>(bytes));
                            thumbB64 = base64_encode(bytes.data(), bytes.size());
                        }
                    }
                }
            } catch (...) {}
        }

        std::string json = "{\"active\":true";
        json += ",\"title\":\"" + json_escape(title) + "\"";
        json += ",\"artist\":\"" + json_escape(artist) + "\"";
        json += ",\"album\":\"" + json_escape(album) + "\"";
        json += ",\"appName\":\"" + json_escape(appName) + "\"";
        json += ",\"rawAppId\":\"" + json_escape(rawApp) + "\"";
        json += ",\"isPlaying\":" + std::string(isPlaying ? "true" : "false");
        json += ",\"positionMs\":" + std::to_string(posMs);
        json += ",\"durationMs\":" + std::to_string(durMs);
        if (!thumbB64.empty()) {
            json += ",\"artworkBase64\":\"" + thumbB64 + "\"";
        }
        json += "}";
        return json;
    } catch (...) {
        return "{\"active\":false}";
    }
}

static bool send_control(
    const GlobalSystemMediaTransportControlsSessionManager& manager,
    const std::string& cmd) {
    auto session = pick_session(manager);
    if (!session) return false;
    try {
        if (cmd == "play") return session.TryPlayAsync().get();
        if (cmd == "pause") return session.TryPauseAsync().get();
        if (cmd == "toggle" || cmd == "playpause") return session.TryTogglePlayPauseAsync().get();
        if (cmd == "next" || cmd == "skip_next") return session.TrySkipNextAsync().get();
        if (cmd == "previous" || cmd == "prev" || cmd == "skip_previous") return session.TrySkipPreviousAsync().get();
    } catch (...) {}
    return false;
}

int main() {
    SetConsoleOutputCP(CP_UTF8);
    winrt::init_apartment(winrt::apartment_type::multi_threaded);

    GlobalSystemMediaTransportControlsSessionManager manager{nullptr};
    try {
        manager = GlobalSystemMediaTransportControlsSessionManager::RequestAsync().get();
    } catch (...) {
        std::cout << "{\"error\":\"smtc_unavailable\"}" << std::endl;
        return 1;
    }

    std::string line;
    while (std::getline(std::cin, line)) {
        while (!line.empty() && (line.back() == '\r' || line.back() == '\n' || line.back() == ' ')) {
            line.pop_back();
        }
        if (line.empty()) continue;
        if (line == "quit" || line == "exit") {
            std::cout << "{\"ok\":true}" << std::endl;
            break;
        } else if (line == "poll") {
            std::cout << poll_json(manager, false) << std::endl;
        } else if (line == "poll_thumb") {
            std::cout << poll_json(manager, true) << std::endl;
        } else {
            bool ok = send_control(manager, line);
            std::cout << (ok ? "{\"ok\":true}" : "{\"ok\":false}") << std::endl;
        }
    }
    return 0;
}
