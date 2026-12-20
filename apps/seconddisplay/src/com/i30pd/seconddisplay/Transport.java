package com.i30pd.seconddisplay;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** How the lines arrive: Bluetooth RFCOMM now (BtTransport); Wi-Fi or USB later implement the same. The screens see only
 *  lines (MainActivity.handle) and send commands through Link.out. */
public interface Transport {
    /** Blocks until a sender is connected (or close()). */
    Link open()throws IOException,InterruptedException;
    /** Stops a waiting open() and the link. */
    void close();
    /** One line for the status: what it waits on. */
    String waiting();

    final class Link implements Closeable {
        public final InputStream in;public final OutputStream out;public final String peer;private final Closeable c;
        public Link(InputStream in,OutputStream out,String peer,Closeable c){this.in=in;this.out=out;this.peer=peer;this.c=c;}
        /** One command line to the sender (Frame.ping / rec). */
        public void send(String line)throws IOException{byte[] b=(line+"\n").getBytes("UTF-8");
            synchronized(out){writing=System.nanoTime()/1000000;try{out.write(b);out.flush();}finally{writing=0;}}}
        /** A line and the raw bytes it announces (바이너리 조각, BtUpdate.BIN_HEAD), one write: no other line between them. */
        public void send(String head,byte[] d,int off,int n)throws IOException{byte[] h=(head+"\n").getBytes("UTF-8"),b=new byte[h.length+n];
            System.arraycopy(h,0,b,0,h.length);System.arraycopy(d,off,b,h.length,n);
            synchronized(out){writing=System.nanoTime()/1000000;try{out.write(b);out.flush();}finally{writing=0;}}}
        /** When the write under way began (ms, nanoTime's clock), 0: none. */
        private volatile long writing;
        /** A write blocked longer than ms: the car stopped reading (owner 12-10: 설치가 멈추고 강제 종료해야 이어짐). A Bluetooth
         *  write then waits for ever, and every send behind it (the one tx thread, 차로 보내기's parts) with it, while the
         *  car's heartbeats keep the silence check quiet: the app was stuck until it was killed. The ping thread closes such
         *  a link; the blocked write throws, the link loop connects again and a send goes on from where the car has it. */
        public boolean stalled(long ms){long w=writing;return w>0&&System.nanoTime()/1000000-w>ms;}
        public void close(){try{c.close();}catch(IOException e){/* gone */}}
    }
}
