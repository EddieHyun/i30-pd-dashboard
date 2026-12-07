package com.veloster.carplayhub;

/** Owns only discovery started here. Pairing never removes or reconnects another device. */
public final class BluetoothSession {
    public interface Radio {
        boolean enabled() throws Exception;
        boolean discovering() throws Exception;
        boolean scan() throws Exception;
        boolean cancel() throws Exception;
        int bondState(String address) throws Exception;
        boolean pair(String address) throws Exception;
    }
    private final Radio radio;
    private boolean ownsDiscovery;
    public BluetoothSession(Radio radio){this.radio=radio;}
    public String scan()throws Exception{
        if(!radio.enabled())return "블루투스 꺼짐";
        if(radio.discovering())return "이미 검색 중";
        if(!radio.scan())return "검색 요청 거부됨";
        ownsDiscovery=true;return "주변 기기 검색 중";
    }
    public void stop()throws Exception{
        if(ownsDiscovery){
            if(!radio.discovering()||radio.cancel())ownsDiscovery=false;
            else throw new IllegalStateException("Discovery cancellation was rejected");
        }
    }
    public void finished(){ownsDiscovery=false;}
    public String pair(String address)throws Exception{
        if(address==null||!address.matches("(?i)[0-9a-f]{2}(?::[0-9a-f]{2}){5}"))return "기기 주소 확인 불가";
        if(!radio.enabled())return "블루투스 꺼짐";
        int state=radio.bondState(address);
        if(state==12)return "이미 페어링됨 · 연결은 해당 앱에서";
        if(state==11)return "페어링 진행 중";
        if(state!=10)return "페어링 상태 확인 불가";
        stop();
        return radio.pair(address)?"페어링 요청 · PIN 창은 차량 화면에서 확인":"페어링 요청 거부됨";
    }
}
