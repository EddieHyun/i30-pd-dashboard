/* What tests/native/compare.mjs and scripts/build_native.py --check run on the computer: the cores into files, no sound.
 *   fx <a|b> <sr> <in> <out> <view> <space> <vol>        a core's floats through the pages' graph (rig.c's mix)
 *   core <a|b> <engine> <sr> <frames> <out> <params...>   one 20-double record per block, floats out *   rig [report]   the car's values through the whole rig, every engine: levels, clicks, silence, NaN, each slider's effect; exit 1 on a failure */
#include "../../shared/native/rig.c"
#include <stdio.h>
#include <time.h>
static double now(void){struct timespec t;clock_gettime(CLOCK_MONOTONIC,&t);return t.tv_sec+t.tv_nsec*1e-9;}
/* bench <sr> [seconds] [a|b]: rig_bench for every engine */
static void bench(double sr,double sec,const char *only){
    for(int k=0;k<2;k++)for(int e=0;(!only||*only==(k?'b':'a'))&&e<(k?B_ENGINES:A_ENGINES);e++){double o[5];if(!rig_bench(k,e,sr,sec,o))continue;
        printf("%c%d phys %.4f",k?'B':'A',e,o[0]);if(k)printf(" loop %.4f grain %.4f bake %.2f %.2f",o[1],o[2],o[3],o[4]);printf("\n");fflush(stdout);}
}
static int graph(char **v){
    int isA=v[2][0]=='a',ch=isA?4:2,n=2048;double sr=atof(v[3]);FILE *in=fopen(v[4],"rb"),*out=fopen(v[5],"wb");Rig *r=rig_new(!isA,sr,n);if(!in||!out||!r)return 3;
    r->p[P_VIEW]=atof(v[6]);if(!isA)r->p[P_SPACE]=atof(v[7]);static float x[4*2048],c[4][2048];
    while(fread(x,4,ch*n,in)==(size_t)(ch*n)){
        memset(c,0,sizeof c);for(int i=0;i<n;i++)for(int k=0;k<ch;k++)c[k][i]=x[i*ch+k];
        if(isA)for(int i=0;i<n;i+=BLOCK)filtersA(r,c[0]+i,c[1]+i,c[2]+i,c[3]+i);
        mix(r,atof(v[8]),c[0],c[1],c[2],c[3]);for(int i=0;i<n;i++){fwrite(&c[0][i],4,1,out);fwrite(&c[1][i],4,1,out);}
    }
    fclose(in);fclose(out);rig_free(r);return 0;
}
/* ---- rig: a made-up drive at the head unit's 80 ms, blocks of 2048 */
#define SEC 13
#define NF (SEC*44100/2048*2048)
static float SL[NF],SR_[NF];static int fails,report;
#define CHECK(c,...) do{if(!(c)){fails++;printf("FAIL ");printf(__VA_ARGS__);printf("\n");}}while(0)
static void defaults(int kind,int e,double *p){
    memset(p,0,P_N*sizeof*p);p[P_ENGINE]=e;p[P_FIT]=1;if(!kind){a_default(e,p+P_A);return;}
    for(int i=0;i<4;i++)p[P_USER+i]=1;p[P_PIPE]=1;p[P_MUFF]=.35;p[P_ROUGH]=1;p[P_MODE]=M_PHYS;p[P_LOOPS]=6;p[P_GRAIN]=4;p[P_SPACE]=1;
}
/* 0 idle, 2 pull in 2nd, 5 upshift, 5..6.5 pull to the limiter, 7.5 overrun, 9 downshift with a blip, 10 cruise, 11 off */
static Car drive(double t){
    Car c={750,0,NAN,0,6500,.08,1,1};
    if(t>=2&&t<5){c.rpm=2000+(t-2)*1300;c.pedal=1;c.speed=(t-2)*20;c.gear=2;}
    else if(t<7.5&&t>=5){c.rpm=fmin(6480,t<5.2?5900-(t-5)*7000:4500+(t-5.2)*1500);c.pedal=1;c.speed=70;c.gear=3;}
    else if(t<9&&t>=7.5){c.rpm=6400-(t-7.5)*1900;c.speed=80;c.gear=3;}
    else if(t<9.4&&t>=9){c.rpm=3550+(t-9)*4000;c.speed=70;c.gear=2;}
    else if(t<11&&t>=9.4){c.rpm=2600;c.pedal=.18;c.speed=60;c.gear=4;}
    else if(t>=11)c.rpm=NAN;
    c.boost=isnan(c.rpm)?NAN:c.pedal*1.1;return c;
}
/* p2 from second `at` on */
static double run(int kind,const double *p,const double *p2,double at,double vol,Out o,double hold){
    Rig *r=rig_new(kind,44100,2048);if(!r){fails++;return 0;}o.volume=vol;rig_param(r,p);
    if(rig_wants(r)){Bank *b=bank_make((int)p[P_ENGINE],44100,p[P_MUFF],p[P_PIPE],rig_wants(r),1,0,0);rig_bank(r,b,p);}
    for(int i=0;i<NF;i+=2048){double t=i/44100.;if(p2&&t>=at){rig_param(r,p2);}Car c=drive(hold>=0?hold:t);rig_car(r,&c);CHECK(rig_render(r,2048,&o,0,SL+i,SR_+i),"render");}
    int h=rig_flames(r);rig_free(r);return h;
}
static double rms(double a,double b){double s=0;int i=a*44100,j=b*44100,n=j-i;for(;i<j;i++)s+=SL[i]*SL[i]+SR_[i]*SR_[i];return sqrt(s/(2*n));}
/* the sharpest corner: the third difference's largest value */
static double corner(double a,double b){double m=0;for(int i=a*44100+3;i<b*44100;i++)m=fmax(m,fabs(SL[i]-3*SL[i-1]+3*SL[i-2]-SL[i-3]));return m;}
static double quiet(double a,double b){double m=9;for(double t=a;t+.05<=b;t+=.05)m=fmin(m,rms(t,t+.05));return m;}
static int rig_check(void){
    static const char *AN[]={"pipe","muffler","uneven","rough","pops","turbo","exhaust","intake","mech"},*BN[]={"exhaust","intake","mech","turbo+gear","pipe","muffler","rough","mode","loops","grain","space"};
    static const double ALO[]={.4,0,0,0,0,0,0,0,0},AHI[]={5,1,1.5,2,2,1.5,1.5,2,2},BLO[]={0,0,0,0,.6,0,0,0,2,1,0},BHI[]={1.6,1.6,1.6,1.6,1.7,.9,3,2,12,12,2};
    static float KL[NF],KR[NF];Out o={1,1,1,0,1,1,1,0,0};double p[P_N],q[P_N];
    for(int kind=0;kind<2;kind++)for(int e=0;e<(kind?B_ENGINES:A_ENGINES);e++){
        char n[8];sprintf(n,"%c%d",kind?'B':'A',e);defaults(kind,e,p);
        int pops=run(kind,p,0,0,1,o,-1);double pk=0,dc=0;for(int i=0;i<NF;i++){pk=fmax(pk,fmax(fabs(SL[i]),fabs(SR_[i])));dc+=SL[i];}
        double idle=rms(1,2),pull=rms(3,4.9),lim=rms(6.7,7.4),over=rms(8,8.9),cruise=rms(10,11),off=rms(12.5,12.9),low=quiet(.5,10.9);
        printf("%s idle %.3f pull %.3f limiter %.3f overrun %.3f cruise %.3f off %.5f quietest %.4f peak %.3f pops %d\n",n,idle,pull,lim,over,cruise,off,low,pk,pops);
        CHECK(pk<=.9001,"%s over the ceiling",n);CHECK(off==0,"%s off is not silence",n);CHECK(pull>.02&&idle>.002&&pull>idle,"%s levels",n);CHECK(low>.0005,"%s a hole in the sound",n);CHECK(fabs(dc/NF)<.03,"%s dc %g",n,dc/NF);
        /* another engine and each slider thrown over in a steady cruise and pull: no corner sharper than the two sounds have themselves */
        double worst=0;int which=-1;
        for(int k=-1;k<(kind?7:A_N);k++){
            memcpy(q,p,sizeof q);if(k<0)defaults(kind,(e+1)%(kind?B_ENGINES:A_ENGINES),q);else if(k==(kind?4:0))q[P_A+k]+=kind?.05:.1;else q[P_A+k]=kind?BHI[k]:AHI[k];   /* a length: one step (its page changes it at once too), the rest: all the way */
            if(!report&&k>=0&&(k+e)%3)continue;
            run(kind,p,q,5.99,1,o,3);double c=corner(5.95,6.4)/fmax(corner(3,5.9),corner(7,10));if(c>worst){worst=c;which=k;}}
        printf("%s click %.2f (%s)\n",n,worst,which<0?"engine":kind?BN[which]:AN[which]);CHECK(worst<1.8,"%s click",n);
        if(!report&&e!=(kind?1:4))continue;   /* all sliders one by one: one engine of each kind, all of them in the report */
        for(int k=0;k<(kind?11:A_N);k++){
            memcpy(q,p,sizeof q);double *s=q+P_A+k;if(kind&&k==8)q[P_MODE]=M_LOOP;if(kind&&k==9)q[P_MODE]=M_GRAIN;
            *s=kind?BLO[k]:ALO[k];run(kind,q,0,0,1,o,-1);memcpy(KL,SL,sizeof SL);memcpy(KR,SR_,sizeof SL);double l=rms(2,11);*s=kind?BHI[k]:AHI[k];run(kind,q,0,0,1,o,-1);double h=rms(2,11),d=0,w=0;
            for(int i=0;i<NF;i++){double a=SL[i]-KL[i],b=SR_[i]-KR[i];d+=a*a+b*b;w+=SL[i]*SL[i]+KL[i]*KL[i];}d=10*log10(d/w);
            printf("%s slider %s level %.1f dB difference %.1f dB\n",n,kind?BN[k]:AN[k],20*log10(h/l),d);
            int no=kind?k==3&&!b_spec(e).turbo:k==A_TURBO&&!a_spec(e).idle;CHECK(no||d>-40,"%s slider %s does nothing",n,kind?BN[k]:AN[k]);}
    }
    /* the app's own stage */
    defaults(0,4,p);o.loud=1;run(0,p,0,0,1,o,-1);double a=rms(3,4.9);o.loud=0;run(0,p,0,0,1,o,-1);printf("loud %+.1f dB\n",20*log10(a/rms(3,4.9)));
    o.volume=0;run(0,p,0,0,0,o,-1);CHECK(rms(3,4.9)<1e-6,"volume 0");
    double sum=0;for(int m=0;m<2;m++){o.cut=m?300:0;run(0,p,0,0,.5,o,0);sum=m?20*log10(rms(3,10)/sum):rms(3,10);}printf("low cut 300 Hz at idle %+.1f dB\n",sum);CHECK(sum<-3,"low cut");
    printf(fails?"FAILED %d\n":"RIG OK\n",fails);return fails?1:0;
}
/* B's rpm falling a long way inside one block: 회전수 맞춤 off, or another engine, on the V10 (fitted: 4200 at the car's idle). Built
 * with the sanitizers (test_native.py) it stops at the first read outside a table. */
static int fall(void){
    static float L[2048],R[2048];Out o={1,1,1,0,1,1,1,0,0};double p[P_N],q[P_N];
    for(int to=5;to<=6;to++)for(double rpm=750;rpm<6500;rpm+=125)for(int pre=0;pre<4;pre++){
        Rig *r=rig_new(1,44100,2048);if(!r)return 3;
        defaults(1,6,p);defaults(1,to,q);q[P_FIT]=0;p[P_SPACE]=q[P_SPACE]=0;rig_param(r,p);
        for(int i=0;i<10+pre;i++){if(i==4+pre)rig_param(r,q);Car c={rpm+i%2,.5,1,60,6500,.08,3,1};rig_car(r,&c);rig_render(r,2048,&o,0,L,R);}
        rig_free(r);}
    for(int k=0;k<3;k++){   /* the same switches on the loops, the grains and A */
        Rig *r=rig_new(k<2,44100,2048);if(!r)return 3;
        defaults(k<2,k<2?6:5,p);p[P_SPACE]=0;
        if(k<2){p[P_MODE]=k;rig_param(r,p);Bank *b=bank_make(6,44100,.35,1,k+1,1,0,0);if(!b)return 3;rig_bank(r,b,p);}else rig_param(r,p);
        for(int i=0;i<400;i++){if(i%4==3){p[P_FIT]=!p[P_FIT];if(k==2)p[P_ENGINE]=i/4%A_ENGINES;rig_param(r,p);}
            Car c={750+i*37%5700,i%3*.5,1,60,6500,.08,3,1};rig_car(r,&c);rig_render(r,2048,&o,0,L,R);}
        rig_free(r);}
    printf("FALL OK\n");return 0;
}
int main(int argc,char **v){
    if(argc>1&&!strcmp(v[1],"fall"))return fall();
    if(argc>1&&!strcmp(v[1],"rig")){report=argc>2;return rig_check();}
    if(argc>8&&!strcmp(v[1],"fx"))return graph(v);
    if(argc>2&&!strcmp(v[1],"bench")){bench(atof(v[2]),argc>3?atof(v[3]):1,argc>4?v[4]:0);return 0;}
    if(argc<7||strcmp(v[1],"core"))return 2;
    int isA=v[2][0]=='a',e=atoi(v[3]);double sr=atof(v[4]),q[20],p[16]={0};FILE *in=fopen(v[5],"rb"),*out=fopen(v[6],"wb");if(!in||!out)return 3;
    for(int i=7;i<argc&&i<23;i++)p[i-7]=atof(v[i]);
    A *a=0;B *b=0;float o[4][BLOCK]={{0}};double fuel=0,t0;long n=0;
    if(isA){a=a_new(sr);a_load(a,e,p);a_seed(a,1,0x3c6ef35);}
    else{
        b=b_new(sr);ParamB k={e,(int)p[0],(int)p[1],(int)p[2],(int)p[3],{p[4],p[5],p[6],p[7]},p[8],p[9],p[10]};b_param(b,&k);
        if(k.mode!=M_PHYS){t0=now();Bank *m=bank_make(e,sr,k.muff,k.pipe,3,0x51f15e,0,0);if(!m)return 4;b_bank(b,m);fprintf(stderr,"bake %.3f\n",now()-t0);}
        b_seed(b,0x1234567);
    }
    t0=now();
    while(fread(q,8,20,in)==20){
        fuel=clampd(fuel+q[18],0,1);
        Frame f={q[0],q[1],q[2],q[3],q[4],q[5],q[6],q[7],q[8],q[9],q[10],fuel,(int)q[11],(int)q[12],(int)q[13],(int)q[14],(int)q[15],(int)q[16],(int)q[17]};
        if(isA)a_render(a,&f,o[0],o[1],o[2],o[3]);else b_render(b,&f,1,o[0],o[1]);
        fuel=f.fuel;n++;for(int i=0;i<BLOCK;i++)for(int c=0;c<(isA?4:2);c++)fwrite(&o[c][i],4,1,out);
    }
    fprintf(stderr,"cpu %.5f\n",(now()-t0)/(n*BLOCK/sr));
    fclose(in);fclose(out);a_free(a);b_free(b);return 0;
}
