package com.veloster.vehicle;

/** Stock album art that cannot be read counts as none: the phone is told so and its picture is taken; a readable one stays as
 *  it was, a later stock one wins, a new track starts clean. The reading itself (ArtworkLoader) needs a device. */
public final class ArtFallbackTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final String K=ArtCache.key("Moonbird","Coastline Drive");
    static final byte[] PHONE={1,2,3},STOCK={4,5,6};
    static MediaState track(){MediaState m=new MediaState();m.mode(0x31);title(m,"Coastline Drive",0);return m;}
    static void title(MediaState m,String t,long now){m.update(0,true,t,true,"Moonbird",true,1000,true,200000,false,now);}
    static void usb(MediaState m,String t,boolean fresh,long now){m.update(0,true,t,true,"Moonbird",false,-1,false,-1,fresh,now);}
    static void usbTime(MediaState m,long now){m.update(0,false,null,false,null,true,0,true,200000,false,now);m.playback(0,1);}
    static boolean line(MediaLine l,MediaState m,long now){MediaState.Snapshot s=m.snapshot(now);return l.next(s,s.hasArt,now).contains("\"art\":true");}

    public static void main(String[] a){
        // unreadable: art until read, then none, then the phone's picture is taken
        MediaState m=track();MediaLine l=new MediaLine();
        m.artwork(0,true,"content://media/x",null,false);
        check(line(l,m,0),"not read yet: the stock app has art");
        check(!m.fill(K,PHONE),"not read yet: the phone's is not taken");
        check(m.snapshot(100).artRead(false,100),"first result: logged");
        check(!line(l,m,100),"unreadable: the phone is told none");
        check(!m.snapshot(200).artRead(false,200),"once a track");
        check(m.fill(K,PHONE),"the phone's is taken");
        MediaState.Snapshot s=m.snapshot(300);
        check(s.artworkBytes!=null&&s.artworkBytes[0]==1&&s.artworkUri.isEmpty()&&s.hasArt,"and shown");

        // a stock address that comes late wins over the phone's
        m.artwork(0,true,"content://media/x",null,false);s=m.snapshot(400);
        check(s.artworkBytes==null&&s.artworkUri.equals("content://media/x")&&s.hasArt,"the new address is read");
        s.artRead(true,400);check(m.snapshot(500).hasArt&&!m.fill(K,PHONE),"read: the stock one stays");

        // readable: as before
        m=track();m.artwork(0,true,"file:///x/image",null,false);
        check(m.snapshot(0).artRead(true,0)&&m.snapshot(0).hasArt&&!m.fill(K,PHONE),"readable: unchanged");
        m=track();m.artwork(0,false,null,STOCK,false);m.snapshot(0).artRead(true,0);
        check(m.snapshot(0).hasArt&&!m.fill(K,PHONE)&&m.snapshot(0).artworkBytes[0]==4,"readable bytes: unchanged");

        // broken bytes: the same way
        m=track();m.artwork(0,false,null,STOCK,false);m.snapshot(0).artRead(false,0);
        check(!m.snapshot(0).hasArt&&m.fill(K,PHONE)&&m.snapshot(0).artworkBytes[0]==1,"broken bytes: the phone's");

        // the address sent again and again: none stays none (no flapping) until a read works; the phone's waits for that read
        m=track();for(int i=0;i<60;i++){m.artwork(0,true,"file:///x/image",null,false);
            check(m.snapshot(i*1000).hasArt==(i==0),"sent again at "+i+" s");
            if(i>0)check(!m.fill(K,PHONE),"an address not read yet");
            m.snapshot(i*1000).artRead(false,i*1000);}
        m.artwork(0,true,"file:///x/image",null,false);m.snapshot(60000).artRead(true,60000);
        check(m.snapshot(60000).hasArt,"written at last: art");

        // nobody reads (screen off): a new address counts again after RETRY_MS, the phone asks and that reads it
        m=track();m.artwork(0,true,"file:///x/image",null,false);m.snapshot(0).artRead(false,0);
        check(!m.snapshot(3600000).hasArt,"the same address: still none");
        m.artwork(0,true,"file:///x/image",null,false);
        check(!m.snapshot(MediaState.RETRY_MS-1).hasArt&&m.snapshot(MediaState.RETRY_MS).hasArt,"a new one: after RETRY_MS");

        // unreadable, but the one kept for the track is shown: no need of the phone
        m=track();m.artwork(0,true,"file:///x/image",null,false);
        check(m.snapshot(0).artRead(true,0)&&m.snapshot(0).hasArt&&!m.fill(K,PHONE),"kept one shown");

        // the next track: clean, also when the old track's read ends late
        m=track();m.artwork(0,true,"file:///x/image",null,false);MediaState.Snapshot old=m.snapshot(0);old.artRead(false,0);
        title(m,"Tollgate",1000);check(!m.snapshot(1000).hasArt,"no art yet");
        m.artwork(0,true,"file:///x/image",null,false);check(m.snapshot(1000).hasArt,"next track: not failed");
        check(!old.artRead(false,1100)&&m.snapshot(1100).hasArt,"the old read changes nothing");
        check(!m.fill(K,PHONE),"the old track's picture is not taken");
        check(m.snapshot(1200).artRead(false,1200),"next track: its own line");

        // no stock art at all: as before
        m=track();check(!m.snapshot(0).hasArt&&m.fill(K,PHONE)&&m.snapshot(0).hasArt,"none from the stock app: the phone's");

        // USB as the stock app sends it (V141 HKMC_USBMusic): the title with "invisible", then the time, then the file's path or null
        m=new MediaState();m.mode(0x31);l=new MediaLine();usb(m,"Coastline Drive",true,0);usbTime(m,300);m.artwork(0,true,"/storage/usb0/a/01.mp3",null,false);
        check(m.snapshot(300).title.equals("Coastline Drive"),"a new track's title is taken");
        check(m.snapshot(300).artworkUri.equals("/data/data/com.daudio.av.app.usbmusic/files/image"),"the picture the stock app saved, not the music file");
        check(line(l,m,300),"art of its own");m.snapshot(300).artRead(true,300);
        usb(m,"Tollgate",true,60000);MediaState.Snapshot n=m.snapshot(60000);
        check(n.title.equals("Tollgate")&&n.artist.equals("Moonbird")&&n.artworkUri.isEmpty()&&n.positionMs<0,"the next one: its title at once, not the old art or time");
        String nl=l.next(n,n.hasArt,60000);check(nl.contains("\"art\":false")&&nl.contains("\"k\":\"moonbird\\ntollgate\""),"the phone is asked for it: "+nl);
        usbTime(m,60300);m.artwork(0,true,null,null,false);   // no picture in the file
        n=m.snapshot(60300);nl=l.next(n,n.hasArt,60300);check(nl!=null&&nl.contains("\"dur\":200000")&&nl.contains("\"art\":false"),"with its length: "+nl);
        check(m.fill(ArtCache.key("Moonbird","Tollgate"),PHONE)&&m.snapshot(60400).artworkBytes!=null,"the phone's is taken without a restart of the track");
        usb(m,"Tollgate",false,70000);check(m.snapshot(70000).artworkBytes!=null,"the same track from the start: kept");
        m.update(0,false,null,false,null,false,0,false,0,true,80000);check(m.snapshot(80000).title.isEmpty(),"invisible without a title: no track, as before");
        MediaState b=new MediaState();b.mode(0x36);b.update(1,true,"Tollgate",true,"Moonbird",false,0,false,0,true,0);
        check(b.snapshot(0).title.isEmpty(),"BT: invisible is no track, as before");
        m=new MediaState();m.update(5,true,"Tune",true,"Band",false,0,false,0,true,0);m.artwork(5,true,"/storage/sdcard0/a.mp3",null,false);
        check(m.snapshot(0).title.equals("Tune")&&m.snapshot(0).artworkUri.equals("/data/data/com.daudio.av.app.mymusic/files/image"),"내 음악: the same");

        // Bluetooth, CarPlay, Android Auto, iPod: their art as before
        String[] in={"/x/y.png","/x/y.png","image","artwork_update","/data/data/com.google.android.projection.sink/files/gpm_artwork"};
        String[] out={"/data/data/com.daudio.av.app.usbmusic/files/image","/x/y.png","/data/data/com.daudio.av.app.ipodmusic/files/image","/data/data/com.daudio.app.dipo/files/image","/data/data/com.google.android.projection.sink/files/image"};
        int[] mode={0x31,0x36,0x34,0x73,0x74};
        for(int i=0;i<5;i++){m=new MediaState();m.mode(mode[i]);m.update(i,true,"T",true,"A",false,0,false,0,false,0);m.artwork(i,true,in[i],null,false);
            check(m.snapshot(0).artworkUri.equals(out[i]),"source "+i+": "+m.snapshot(0).artworkUri);}

        // broadcasts that are not as expected: nothing thrown, the last whole track is there
        java.util.Random r=new java.util.Random(1);String[] w={null,""," ","T","/storage/usb0/x.mp3","null","content://media/x",new String(new char[5000]).replace('\0','/')};
        m=new MediaState();
        for(int i=0;i<200000;i++){int s0=r.nextInt(8)-1;long at=i*10L;
            switch(r.nextInt(6)){
                case 0:m.mode(r.nextInt(6)==0?-1:mode[r.nextInt(5)]);break;
                case 1:m.artwork(s0,r.nextBoolean(),w[r.nextInt(w.length)],r.nextInt(4)==0?new byte[r.nextInt(3)]:null,r.nextInt(5)==0);break;
                case 2:m.snapshot(at).artRead(r.nextBoolean(),at);break;
                case 3:m.fill(m.key(s0),PHONE);break;
                default:m.update(s0,r.nextBoolean(),w[r.nextInt(w.length)],r.nextBoolean(),w[r.nextInt(w.length)],r.nextBoolean(),r.nextLong(),r.nextBoolean(),r.nextLong(),r.nextInt(4)==0,at);}
            l.next(m.snapshot(at),m.snapshot(at).hasArt,at);}
        m.mode(0x36);m.mode(0x31);usb(m,"Last",true,3000000);check(m.snapshot(3000000).title.equals("Last"),"and goes on");

        // the reason, without the path
        check(MediaState.artWhy(new java.io.FileNotFoundException("/x/image: open failed: EACCES (Permission denied)")).equals("denied"),"denied");
        check(MediaState.artWhy(new java.io.FileNotFoundException("/x/image: open failed: ENOENT")).equals("missing"),"missing");
        check(MediaState.artWhy(new SecurityException("/x")).equals("denied")&&MediaState.artWhy(new java.io.IOException("/x")).equals("IOException"),"other");
        System.out.println("ArtFallbackTest ok");
    }
}
