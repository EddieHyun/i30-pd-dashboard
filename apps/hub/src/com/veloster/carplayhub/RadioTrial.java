package com.veloster.carplayhub;

import java.util.Arrays;

/** Explicit trial only. The first write always follows a durable, complete backup. */
public final class RadioTrial {
    public interface Radio {
        int wifiState() throws Exception;
        int apState() throws Exception;
        byte[] config() throws Exception;
        boolean wifi(boolean on) throws Exception;
        boolean ap(byte[] config, boolean on) throws Exception;
        boolean config(byte[] config) throws Exception;
        boolean noWifiInterfaces() throws Exception;
    }
    public interface Store {
        Snapshot load() throws Exception;
        boolean save(Snapshot snapshot) throws Exception;
        boolean clear() throws Exception;
    }
    public interface Clock {
        long now();
        void sleep(long millis) throws Exception;
    }
    public static final class Snapshot {
        public final boolean wifiOn;
        private final byte[] config;
        public Snapshot(boolean wifiOn, byte[] config) {
            if (config == null || config.length == 0) throw new IllegalArgumentException("Missing AP config");
            this.wifiOn = wifiOn;
            this.config = config.clone();
        }
        public byte[] config() { return config.clone(); }
    }
    private final Radio radio;
    private final Store store;
    private final Clock clock;
    public RadioTrial(Radio radio, Store store, Clock clock) {
        this.radio = radio; this.store = store; this.clock = clock;
    }
    private boolean await(boolean ap, int state, long timeout) throws Exception {
        long until = clock.now() + timeout;
        do {
            if ((ap ? radio.apState() : radio.wifiState()) == state) return true;
            clock.sleep(200);
        } while (clock.now() < until);
        return (ap ? radio.apState() : radio.wifiState()) == state;
    }
    public String start(byte[] trialConfig) throws Exception {
        if (store.load() != null) return "이전 시험 백업 남음 · 먼저 원상복구";
        if (radio.apState() == 13) return "핫스팟 이미 켜짐 · 바꾼 것 없음";
        int wifi = radio.wifiState();
        if (radio.apState() != 11 || (wifi != 1 && wifi != 3))
            return "Wi-Fi·AP 상태 불안정 · 바꾼 것 없음";
        byte[] before = radio.config();
        if (before == null || before.length == 0 || trialConfig == null || trialConfig.length == 0)
            return "핫스팟 설정 읽기 실패 · 백업 못 해 바꾼 것 없음";
        Snapshot saved = new Snapshot(wifi == 3, before);
        if (!store.save(saved)) return "백업 저장 실패 · 무선 설정 그대로";
        if (wifi == 3 && (!radio.wifi(false) || !await(false, 1, 6000)))
            return "Wi-Fi 끄기 실패·시간 초과 · 백업 남김 · 원상복구 필요";
        if (!radio.ap(trialConfig, true) || !await(true, 13, 15000))
            return "핫스팟 요청 실패·시간 초과 · 원상복구 필요";
        return "AP 상태 13 확인 · 다음: IP 주소, iPhone에서 SSID 보이는지";
    }
    public String restore() throws Exception {
        Snapshot saved = store.load();
        if (saved == null) return "복구할 시험 백업 없음 · 바꾼 것 없음";
        boolean failedInactive = radio.apState() == 14 && radio.wifiState() == 1 && radio.noWifiInterfaces();
        if (!failedInactive && radio.apState() != 11 && (!radio.ap(null, false) || !await(true, 11, 15000)))
            return "핫스팟 꺼짐 확인 실패 · 백업 남김 · 다시 복구";
        if (!radio.config(saved.config())) return "AP 설정 복원 요청 실패 · 백업 남김";
        long until = clock.now() + 4000;
        while (!Arrays.equals(saved.config(), radio.config()) && clock.now() < until) clock.sleep(200);
        if (!Arrays.equals(saved.config(), radio.config())) return "복원한 AP 설정 확인 실패 · 백업 남김";
        int target = saved.wifiOn ? 3 : 1;
        if (radio.wifiState() != target && (!radio.wifi(saved.wifiOn) || !await(false, target, 6000)))
            return "Wi-Fi 상태 복원 확인 실패 · 백업 남김";
        if (radio.apState() == 14 && radio.wifiState() == 1 && radio.noWifiInterfaces())
            return "AP 설정 · Wi-Fi 꺼짐 복구됨 · AP 드라이버 실패 상태14 남아 백업 유지 · 다음 시작 뒤 다시 확인";
        if (radio.apState() != 11) return "복구 뒤 AP 꺼짐 재확인 실패 · 백업 남김";
        if (!store.clear()) return "설정 복원 확인 · 백업 표시 못 지움 · 다음 실행 때 다시 확인";
        return "원상복구 확인 · AP 설정 · Wi-Fi 상태";
    }
}
