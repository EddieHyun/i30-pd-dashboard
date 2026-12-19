package com.veloster.dashboard;

import com.veloster.vehicle.VehicleDash;

/** "hscan play" (시험용 바로가기, owner 12-19 T2): a car's hscandump chunks (i30pd_port/logs RAW lines) through the live
 *  decoder into VehicleDash.hscanPd, the engine's entry, as HscanDataClient's decoder thread does. "hscan cut" drops them there. */
public final class HscanReplay {
    private final HscanFrameDecoder parser;private boolean delivered;
    public HscanReplay(){parser=new HscanFrameDecoder(new HscanFrameDecoder.Sink(){public void record(int function,byte[] data,long receivedAt){VehicleDash.hscanPd(0xc7,function,data,receivedAt);delivered=true;}});}
    /** One chunk as the socket gave it: true when a record went in (a block: the engine may tick). */
    public boolean chunk(byte[] b,long at){
        delivered=false;
        try{parser.accept(b,0,b.length,at);}catch(RuntimeException bad){parser.reset();}   // as the live decoder: one bad frame dropped
        return delivered;
    }
}
