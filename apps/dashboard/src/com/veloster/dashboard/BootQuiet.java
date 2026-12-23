package com.veloster.dashboard;

/** The boot rush: the floating window comes up at the end of the boot queue (~70-90 s; about 38 s in our car since its boots became
 *  faster on 12-03), while the stock CarPlay, Bluetooth and navi are still starting: SYSTEM_READY, BTCM_INIT_COMPLETED and the navi start wait behind that queue, which
 *  ended at 73-92 s uptime in the car (BOOT_TIME.md). Until UNTIL_MS of uptime the
 *  window ticks once a second and OBD does not start, so our ~3.7 requests a second and 20 frames a second are not added to it.
 *  hscan does (owner 12-23, VehicleDataClient.early): it is pushed to us, ~12 blocks a second, decoded at background priority. */
public final class BootQuiet {
    private BootQuiet(){}
    /** ponytail: a fixed uptime, the car's latest queue end (92 s) rounded down; listen for the queue's end if it moves a lot. */
    public static final long UNTIL_MS=90000;
    public static final long SLOW_TICK_MS=1000;
    /** How long to hold OBD back at this uptime (0: start now). */
    public static long holdMs(long uptimeMs){return Math.max(0,UNTIL_MS-uptimeMs);}
}
