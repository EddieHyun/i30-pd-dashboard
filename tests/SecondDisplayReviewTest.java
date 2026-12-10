import com.i30pd.seconddisplay.Frame;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** The 2026-12-08 review's cases (i30pd_port/logs/2026-12-08/sd_review.md): a replay never reaches what the car
 *  keeps, a release build reads no test extras, and the car side's fixes that live in
 *  Android-only code (checked in the source, as nothing on the host runs it). */
public final class SecondDisplayReviewTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String src(String p)throws Exception{return new String(Files.readAllBytes(Paths.get(p)),StandardCharsets.UTF_8);}
    public static void main(String[] a)throws Exception{
        // 1·5: a replay's car lines are live only; its state lines show
        for(int k:new int[]{Frame.CFG,Frame.POWER,Frame.TAXI,Frame.MAINT,Frame.ACK})check(Frame.liveOnly(k),"live only: "+k);
        for(int k:new int[]{Frame.STATE,Frame.LABELS,Frame.HELLO,Frame.HEARTBEAT,Frame.PONG,Frame.NONE})check(!Frame.liveOnly(k),"a replay shows: "+k);
        String ma=src("apps/seconddisplay/src/com/i30pd/seconddisplay/MainActivity.java");
        check(ma.contains("if(!record&&Frame.liveOnly(frame.kind))")&&ma.contains("if(DriveLog.live(record,test))"),"handle(): the replay gates");
        // 4: test extras only on a --test (debuggable) build, before any is read
        int gate=ma.indexOf("testPath(getIntent());"),first=ma.indexOf("Extra(\"");
        check(gate>0&&gate<first&&ma.contains("super.onNewIntent(in);testPath(in);")&&ma.contains("FLAG_DEBUGGABLE)==0)in.replaceExtras"),"extras dropped first");
        check(src("scripts/build.py").contains("\"--debug-mode\"] if args.test"),"build.py --test");
        // 의심 1·2: the car builds the phone's lines only while a phone streams; the records line's first send is not lost to
        // a wrapped Long.MIN_VALUE (now - MIN_VALUE < 0, so it was never sent)
        String vd=src("shared/src/com/veloster/vehicle/VehicleDash.java");
        check(!vd.contains("editsLineAt=Long.MIN_VALUE;")&&vd.contains("editsLineAt=Long.MIN_VALUE/2"),"no wrap");
        long now=5000;check(now-Long.MIN_VALUE/2>=2000&&now-Long.MIN_VALUE<2000,"why /2");
        check(vd.contains("if(CarOutlet.clients.get()==0){editsLineAt")&&vd.contains("if(CarOutlet.clients.get()==0)powerSent=0;")&&vd.contains("if(CarOutlet.clients.get()==0){taxiStatus"),"gated on clients");
        check(com.veloster.vehicle.CarOutlet.clients.get()==0,"no client, none counted");
        // 의심 5: an old Bluetooth thread that missed off's close stops before connecting
        String bt=src("shared/src/com/veloster/vehicle/CarBtOut.java");
        int set=bt.indexOf("sock=s;"),chk=bt.indexOf("Thread.currentThread()!=thread)throw"),con=bt.indexOf("s.connect();");
        check(set>0&&set<chk&&chk<con,"thread checked between sock=s and connect");
        // owner 12-10: every button that sends to the car is dimmed without a car (Sheet "⊘ ", no tap) and says 차 연결 없음;
        // a send the link cut is 보내기 실패, never 전송됨
        String d="apps/seconddisplay/src/com/i30pd/seconddisplay/";String ss=src(d+"SoundSheet.java"),cu=src(d+"CarUpdateUi.java"),sh=src(d+"Sheet.java");
        String ab=src(d+"ApplyBar.java");   // 소리 · 플로팅: the [차에 적용] bar (owner 12-10 안 A), dim without a car, no tap
        check(ab.contains("if(s.link){r=tr(\"정차 시 적용\");main=\"차에 적용\";kind=1;}else{r=tr(\"연결 시 적용 가능\");main=\"차 연결 없음\";kind=0;}")&&ab.contains("if(kind==1)m.setOnClickListener(")
            &&ss.contains("public void apply(){if(a.link!=null)send();open();}"),"소리 · 플로팅: 차에 적용 dimmed");
        check(ma.contains("\"⊘ 지금 백업 받기: 차 연결 없음\");acts.add(link==null?null:")&&ma.contains("link==null?\"⊘ 백업으로 복원: 차 연결 없음\":")&&ma.contains("acts.add(link==null||fs.isEmpty()?null:"),"백업 받기 · 차에 복원 dimmed");
        String uc=src(d+"UpdateCard.java");   // owner 12-10 B안: the car's card, its button dim and 차 연결 필요 without a car
        check(cu.contains("else if(live==null){d.chip=\"차 연결 없음\";d.chipKind=UpdateCard.WARN;d.step=1;d.btn=\"차로 보내기\";d.btnKind=UpdateCard.DIM;d.note=\"차 연결 필요\";}")&&cu.contains("if(a.link==null)put(it,ac,\"⊘ 속도 측정: 차 연결 없음\",null);")
            &&uc.contains("if(kind==DIM||tap==null){b.setAlpha(0.5f);b.setClickable(false);}"),"차로 보내기 · 속도 측정 dimmed");
        // owner 12-10: the phone app's own update stopped and went on only after the app was killed. The installer screen
        // waits for this app in front and, Android 8+, 이 출처 허용 (upd_pending, onResume goes on, after a restart too); no
        // dialog holds the download (the card shows it, 취소 there); a car that reads no more closes the link (STALL_MS)
        int ins=ma.indexOf("    void install(File f){"),ie=ma.indexOf("    private void installPending(){");String in=ins>0&&ie>ins?ma.substring(ins,ie):"";
        check(in.indexOf("if(!front)return;")>0&&in.indexOf("canRequestPackageInstalls()")>in.indexOf("if(!front)return;")&&in.indexOf("ACTION_VIEW")>in.indexOf("canRequestPackageInstalls()")
            &&in.indexOf("prefs.edit().putString(\"upd_pending\"")<in.indexOf("if(!front)return;"),"install: pending first, then front, then 이 출처 허용, then the installer");
        check(ma.contains("front=true;immersive();keep.run();if(board!=null)board.carShown(true);StartReceiver.cancel(this);installPending();}")&&ma.contains("front=false;"),"onResume goes on with a waiting install");
        int pu=ma.indexOf("    void phoneUpdate(){"),pe=ma.indexOf("    private long updShownAt;");check(pu>0&&pe>pu&&!ma.substring(pu,pe).contains("dlg(")&&!ma.contains("updDlg"),"no dialog holds the download");
        check(ma.contains("if(link==lk&&lk.stalled(STALL_MS)){Log.i(TAG,\"write stalled \"+STALL_MS+\" ms, closing\");lk.close();return;}"),"a stalled write closes the link");
        check(sh.contains("if(off){s=s.substring(2);tap=null;}")&&sh.contains("if(off){r.setClickable(false);r.setAlpha(0.45f);}"),"Sheet: ⊘ is dim and takes no tap");
        check(ma.contains("if(edits.offline()>0)toast(\"보내기 실패 · 연결 시 재전송\");editsChanged();linkChanged();")&&ma.contains("runOnUiThread(new Runnable(){public void run(){linkChanged();}});"),"a cut send: 보내기 실패; the buttons follow the link both ways");
        check(cu.contains("\"보내기 실패 · 연결 시 이어서 보내기\"")&&cu.contains("else a.toast(\"보내기 실패\");"),"차 업데이트 cut: 보내기 실패");
        System.out.println("PASS SecondDisplayReviewTest: replay kept from car values, test extras gated, car lines only for a phone");
    }
}
