package com.i30.installer;

import java.io.File;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketTimeoutException;

/** Runs Flow on the desktop against fake_adbd.py over TCP. args: PORT BASE_URL KEY_DIR install|uninstall|diag|record. Exit 3 = Flow.Stop. */
public class FlowTest {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("notes")) { notes(); return; }
        if (a[0].equals("phone")) { phone(new File(a[1]), new File(a[2])); return; }
        int port = Integer.parseInt(a[0]);
        Flow.Ui ui = new Flow.Ui() {
            public void say(String m) { System.out.println(m); }
            public boolean ask(String q) {   // yes to all, but the font pack only with -Dfonts=y (its default is no)
                System.out.println("ASK " + q); return !q.equals(Flow.FONT_ASK) || "y".equals(System.getProperty("fonts")); }
            public void progress(String l, int p) { if (p == 100 || p == -1) System.out.println("PROGRESS " + p + " " + l); }
        };
        try {
            File diag = Flow.run(a[1], Flow.Mode.valueOf(a[3].toUpperCase()), new File(a[2]), u -> tcp(port), ui);
            if (diag != null) System.out.println("DIAG " + diag);
        } catch (Flow.Stop e) {
            System.out.println("STOP " + e.getMessage());
            System.exit(3);
        }
    }

    /** A new connection each time Flow looks for the car (a drive recording reconnects after a drop). */
    static Adb.Transport tcp(int port) throws IOException {
        Socket s = new Socket("127.0.0.1", port);
        return new Adb.Transport() {
            public void write(byte[] b, int off, int len) throws IOException { s.getOutputStream().write(b, off, len); }
            public int read(byte[] b, int off, int len, int timeoutMs) throws IOException {
                s.setSoTimeout(timeoutMs);
                try { int n = s.getInputStream().read(b, off, len); if (n < 0) throw new IOException("closed"); return n; }
                catch (SocketTimeoutException e) { return 0; }
            }
            public void close() throws IOException { s.close(); }
        };
    }

    /** Release info for the channel buttons: the JSON reader and the notes summary, on GitHub-shaped samples. */
    static void notes() {
        String stable = "{\"url\":\"x\",\"author\":{\"login\":\"sung9155\"},\"tag_name\":\"v1.8.2\",\"name\":\"v1.8.2\",\"published_at\":\"2026-11-04T05:10:00Z\","
            + "\"assets\":[{\"name\":\"dashboard-i30pd-platform.apk\",\"updated_at\":\"2026-11-04T05:09:00Z\"}],"
            + "\"body\":\"## v1.8.2\\r\\n\\r\\n디젤 차의 DPF\\n\\n### 디젤 DPF\\n- PD 디젤 엔진은 표준 요청에 답하지 않아 \\\"—\\\"였습니다. 이제 [현대 전용](https://x) 요청을 `22 ED03`으로 묻습니다.\\n- 둘째\\n\\n### 설치\\n- 무시 caf\\u00e9\"}";
        String[] s = Flow.describe(stable, false, 6);
        check(s[0].equals("v1.8.2 · 2026-11-04"), "stable title: " + s[0]);
        check(s[1].equals("■ 디젤 DPF\n   PD 디젤 엔진은 표준 요청에 답하지 않아 \"—\"였습니다."), "stable summary: " + s[1]);
        String test = "{\"tag_name\":\"test\",\"name\":\"테스트 — v1.8.2 + 칸 바꾸기\",\"published_at\":\"2026-11-02T01:00:00Z\","
            + "\"assets\":[{\"name\":\"myapps-i30pd-platform.apk\",\"updated_at\":\"2026-11-03T01:00:00Z\"},{\"name\":\"dashboard-i30pd-platform.apk\",\"updated_at\":\"2026-11-05T01:00:00Z\"}],"
            + "\"body\":\"> 이 레포는 포크입니다.\\n\\n**테스트 버전 (실차 검증 전)** — 고른 사람만.\\n\\n**대시보드: A (새로)**\\n- 첫 문장입니다. 둘째 문장.\\n\\n**대시보드: B**\\n- [링크](https://y) b caf\\u00e9\\n\\n> **v1.8.2에 정식으로 들어간 것**\\n\\n**대시보드: 옛것**\\n- 옛\"}";
        String[] t = Flow.describe(test, true, 6);
        check(t[0].equals("v1.8.2 + 칸 바꾸기 · 갱신 2026-11-05"), "test title: " + t[0]);
        check(t[1].equals("■ 대시보드: A (새로)\n   첫 문장입니다.\n■ 대시보드: B\n   링크 b café"), "test summary: " + t[1]);
        check(Flow.describe(test, true, 1)[1].equals("■ 대시보드: A (새로)\n   첫 문장입니다."), "heads limit");
        // which branch's phone installer to update to: the newer one, stable on a tie, none when neither is newer or offline
        check("beta".equals(Flow.pick("2026-11-21", "2026-11-22", "2026-11-20")), "pick: beta newer");
        check("main".equals(Flow.pick("2026-11-21", "2026-11-21", "2026-11-20")), "pick: tie → main");
        check("main".equals(Flow.pick("2026-11-21", null, "2026-11-20")), "pick: beta offline");
        check(Flow.pick("2026-11-20", "2026-11-19", "2026-11-20") == null, "pick: nothing newer");
        check(Flow.pick(null, null, "2026-11-20") == null, "pick: offline");
        check(Flow.apkUrl("main").equals(Flow.RELEASES + "/latest/download/i30pd-installer-android.apk"), "apkUrl main");
        check(Flow.apkUrl("beta").equals(Flow.RELEASES + "/download/test/i30pd-installer-android.apk"), "apkUrl beta");
        System.out.println("PASS release notes");
    }
    /** [폰 앱 설치] against a file:// release: get + sha256, already latest, hash mismatch, no phone.json, no APK. */
    static void phone(File rel, File dir) throws Exception {
        Flow.Ui ui = new Flow.Ui() {
            public void say(String m) { System.out.println(m); }
            public boolean ask(String q) { throw new AssertionError("phone app asks nothing: " + q); }
        };
        rel.mkdirs();
        byte[] apk = new byte[50_000]; new java.util.Random(1).nextBytes(apk); apk[0] = 'P'; apk[1] = 'K';
        java.nio.file.Files.write(new File(rel, "seconddisplay.apk").toPath(), apk);
        File src = new File(rel, "seconddisplay.apk");
        String sha = Flow.sha256(src), base = rel.toURI().toString().replaceAll("/$", "");
        java.util.function.Consumer<String> json = h -> { try { java.nio.file.Files.write(new File(rel, "phone.json").toPath(),
                ("{\"versionCode\":14,\"versionName\":\"0.14-abc\",\"sha256\":\"" + h + "\",\"apk\":\"seconddisplay.apk\"}").getBytes("UTF-8")); }
                catch (IOException e) { throw new RuntimeException(e); } };
        java.util.function.Supplier<String> result = () -> { try { return new String(java.nio.file.Files.readAllBytes(new File(dir, "phone_result.txt").toPath()), "UTF-8"); }
                catch (IOException e) { throw new RuntimeException(e); } };
        json.accept(sha);
        File got = Flow.phoneApp(base, 13, "0.13", dir, ui);
        check(got != null && Flow.sha256(got).equals(sha) && got.getParentFile().getName().equals("update"), "phone: downloaded and checked");
        check(result.get().contains("받음 0.14-abc sha256 확인"), "phone: result line " + result.get());
        check(Flow.phoneApp(base, 14, "0.14-abc", dir, ui) == null && result.get().contains("최신 0.14-abc"), "phone: already latest");
        json.accept(sha.replace(sha.charAt(0), sha.charAt(0) == 'a' ? 'b' : 'a'));
        stop(() -> Flow.phoneApp(base, -1, null, dir, ui), "받은 파일 손상 · 다시 받기", "phone: hash mismatch refused");
        check(!new File(dir, "update/seconddisplay.apk").exists() && result.get().contains("해시 불일치"), "phone: bad file deleted");
        json.accept(sha);
        src.delete();
        stop(() -> Flow.phoneApp(base, -1, null, dir, ui), Flow.PHONE_FAIL, "phone: no APK asset");
        check(result.get().contains("APK 못 받음"), "phone: no APK result " + result.get());
        new File(rel, "phone.json").delete();
        stop(() -> Flow.phoneApp(base, -1, null, dir, ui), Flow.PHONE_FAIL, "phone: no phone.json");
        java.nio.file.Files.write(new File(rel, "phone.json").toPath(), "{\"versionCode\":14,\"sha256\":\"x\",\"apk\":\"../evil.apk\"}".getBytes("UTF-8"));
        stop(() -> Flow.phoneApp(base, -1, null, dir, ui), "i30 보조화면 정보 오류 · 잠시 뒤 다시", "phone: bad phone.json");
        // the button for stable: only when that release carries the APK
        check(Flow.describe("{\"tag_name\":\"v1\",\"assets\":[{\"name\":\"dashboard-i30pd-platform.apk\"}]}", false, 1)[2] == null, "phone: stable without the app");
        check("phone".equals(Flow.describe("{\"tag_name\":\"v1\",\"assets\":[{\"name\":\"seconddisplay.apk\"}]}", false, 1)[2]), "phone: stable with the app");
        System.out.println("PASS phone app");
    }
    interface Call { Object run() throws Exception; }
    static void stop(Call c, String msg, String what) throws Exception {
        try { c.run(); } catch (Flow.Stop e) { check(e.getMessage().equals(msg), what + ": " + e.getMessage()); return; }
        throw new AssertionError(what + ": no stop");
    }
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
}
