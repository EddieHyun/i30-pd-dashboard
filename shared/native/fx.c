/* The Web Audio nodes the pages play through, as Chrome computes them (tests/native/fx.mjs compares with Chrome itself). */
#include "synth.h"
/* ---- BiquadFilterNode ---- */
static void bq_set(Biquad *q,double b0,double b1,double b2,double a0,double a1,double a2){q->b0=b0/a0;q->b1=b1/a0;q->b2=b2/a0;q->a1=a1/a0;q->a2=a2/a0;}
void bq_low(Biquad *q,double sr,double hz,double db){double w=2*PI*fmin(hz,sr*.4999)/sr,c=cos(w),al=sin(w)/(2*pow(10,db/20));bq_set(q,(1-c)/2,1-c,(1-c)/2,1+al,-2*c,1-al);}
void bq_high(Biquad *q,double sr,double hz,double db){double w=2*PI*hz/sr,c=cos(w),al=sin(w)/(2*pow(10,db/20));bq_set(q,(1+c)/2,-(1+c),(1+c)/2,1+al,-2*c,1-al);}
void bq_shelf(Biquad *q,double sr,double hz,double db){
    double A=pow(10,db/40),w=2*PI*hz/sr,c=cos(w),r=2*sqrt(A)*sin(w)/2*sqrt(2);
    bq_set(q,A*((A+1)-(A-1)*c+r),2*A*((A-1)-(A+1)*c),A*((A+1)-(A-1)*c-r),(A+1)+(A-1)*c+r,-2*((A-1)+(A+1)*c),(A+1)+(A-1)*c-r);
}
void bq_run(Biquad *q,float *L,float *R,int n){
    double b0=q->b0,b1=q->b1,b2=q->b2,a1=q->a1,a2=q->a2;
    for(int c=0;c<2;c++){
        float *f=c?R:L;double x1=q->x1[c],x2=q->x2[c],y1=q->y1[c],y2=q->y2[c];
        for(int i=0;i<n;i++){double x=f[i],y=b0*x+b1*x1+b2*x2-a1*y1-a2*y2;x2=x1;x1=x;y2=y1;y1=y;f[i]=(float)y;}
        q->x1[c]=x1;q->x2[c]=x2;q->y1[c]=y1;q->y2[c]=y2;
    }
}
/* ---- DynamicsCompressorNode: Chrome's kernel (static curve with a soft knee, a 6 ms look-ahead, a release that adapts, a
 * make-up gain of its own). The curve and its release rate come from a table over the input's level: a log and an exp a sample. */
#define CT 4096
#define CTOP 4.0
struct Comp{double sr,lin,k,kneeDb,knee,ykneeDb,slope,post,attackN,rel[5],det,gain,maxDiff,quietRate;int delay,w;float pre[2][1024],att[CT+2],rate[CT+2];};
static double db(double x){return x>0?20*log10(x):-1000;}
static double lin(double d){return pow(10,.05*d);}
static double knee(const Comp *c,double x,double k){return x<c->lin?x:c->lin+(1-exp(-k*(x-c->lin)))/k;}
static double sat(const Comp *c,double x){return x<c->knee?knee(c,x,c->k):lin(c->ykneeDb+c->slope*(db(x)-c->kneeDb));}
Comp *comp_new(double sr,double thr,double kn,double ratio,double attack,double release){
    Comp *c=calloc(1,sizeof*c);if(!c)return 0;tables_init();
    c->sr=sr;c->lin=lin(thr);c->slope=1/ratio;c->kneeDb=thr+kn;c->knee=lin(c->kneeDb);
    double lo=.1,hi=10000,k=5;
    for(int i=0;i<15;i++){
        double x=c->knee,s=1;if(x>=c->lin){double x2=x*1.001;s=(db(knee(c,x2,k))-db(knee(c,x,k)))/(db(x2)-db(x));}
        if(s<c->slope)hi=k;else lo=k;k=sqrt(lo*hi);
    }
    c->k=k;c->ykneeDb=db(knee(c,c->knee,k));c->post=pow(1/sat(c,1),.6);
    c->attackN=fmax(.001,attack)*sr;double r=release*sr,y1=r*.09,y2=r*.16,y3=r*.42,y4=r*.98;
    c->rel[0]=.9999999999999998*y1+1.8432219684323923e-16*y2-1.9373394351676423e-16*y3+8.824516011816245e-18*y4;
    c->rel[1]=-1.5788320352845888*y1+2.3305837032074286*y2-.9141194204840429*y3+.1623677525612032*y4;
    c->rel[2]=.5334142869106424*y1-1.272736789213631*y2+.9258856042207512*y3-.18656310191776226*y4;
    c->rel[3]=.08783463138207234*y1-.1694162967925622*y2+.08588057951595272*y3-.00429891410546283*y4;
    c->rel[4]=-.042416883008123074*y1+.1115693827987602*y2-.09764676325265872*y3+.028494263462021576*y4;
    c->delay=(int)(.006*sr);c->gain=1;c->maxDiff=-1;
    for(int i=0;i<=CT+1;i++){double x=i*CTOP/CT,a=x<=.0001?1:sat(c,x)/x;c->att[i]=(float)a;c->rate[i]=(float)(lin(fmax(2,-db(a))/(.0025*sr))-1);}
    return c;
}
void comp_free(Comp *c){free(c);}
void comp_rest(Comp *c){c->det=1;}
void comp_run(Comp *c,float *L,float *R,int n){
    for(int o=0;o<n;o+=32){
        int m=n-o<32?n-o:32;double want=asin(clampd(c->det,0,1))/(PI/2),diff=want>0?db(c->gain/want):1,env;
        if(want>c->gain){c->maxDiff=-1;double x=.25*(clampd(diff,-12,0)+12);env=lin(5/(c->rel[0]+x*(c->rel[1]+x*(c->rel[2]+x*(c->rel[3]+x*c->rel[4])))));}
        else{if(c->maxDiff==-1||c->maxDiff<diff)c->maxDiff=diff;env=1-pow(.25/fmax(.5,c->maxDiff),1/c->attackN);}
        double det=c->det,g=c->gain,post=c->post;int w=c->w,r=(w-c->delay)&1023;
        for(int i=o;i<o+m;i++){
            c->pre[0][w]=L[i];c->pre[1][w]=R[i];
            float a=fabsf(L[i]),b=fabsf(R[i]);if(b>a)a=b;
            double u=a*(CT/CTOP);if(u>CT)u=CT;int j=(int)u;double f=u-j,at=a<c->lin?1:c->att[j]*(1-f)+c->att[j+1]*f;
            if(at>det)det+=(at-det)*(c->rate[j]*(1-f)+c->rate[j+1]*f);else det=at;
            if(det>1)det=1;
            if(env<1)g+=(want-g)*env;else{g*=env;if(g>1)g=1;}
            double t=post*sin_(PI/2*g);L[i]=(float)(c->pre[0][r]*t);R[i]=(float)(c->pre[1][r]*t);
            w=(w+1)&1023;r=(r+1)&1023;
        }
        c->det=det;c->gain=g;c->w=w;
    }
}
/* ---- ConvolverNode (two channels in, two out): a block of n at a time, whole, so it adds no delay. Both channels go through
 * one complex FFT of 2 x the block. The response's first 2 x BIG samples in blocks of n; the rest in blocks of BIG, worked out
 * a step per call over the time that offset gives: the memory it walks through is what costs, and this is a third of it. */
#define BIG 8192
#include <stdio.h>
/* 32-bit ARM: this library is built for NEON (scripts/build_native.py), so it is asked for before anything else runs (SynthRig.there) */
int fx_neon(void){static int v=-1;if(v<0){int k=0;char b[1024];FILE *f=fopen("/proc/cpuinfo","r");if(f){while(fgets(b,sizeof b,f))if(strstr(b,"Features")&&(strstr(b," neon")||strstr(b," asimd")))k=1;fclose(f);}v=k;}return v;}
#include "kernel.h"
typedef struct{int n,parts,at;float *tw,*re,*im,*last[2],*H,*X,*Y;}Part;   /* H, X: parts x 4 rows (Lre, Lim, Rre, Rim) of n + 4 */
/* down, up: the reverb works at half the output's rate from 40 kHz on (owner 12-23: it was 45 % of the work on the head unit). What it
 * plays is noise the pages themselves low-pass (a wall takes the top away), so nothing is lost but its part over 10 kHz, under a
 * dry sound that has it all; the two filters' delay is taken off the response's silent start (tests/native: page.mjs, pages). */
#define HB 12                    /* the half-band filter's one-sided odd taps */
struct Conv{int n,big,quiet,total,step,half;Part a,b;float *in[2],*out[2],dn[2][4*HB],up[2][2*HB],hb[2*HB];};
#define ROW(c) ((c)->n+4)
static void fft(const Part *c,float *re,float *im){
    int m=c->n*2;
    for(int i=1,j=0;i<m;i++){int b=m>>1;for(;j&b;b>>=1)j^=b;j^=b;if(i<j){float t=re[i];re[i]=re[j];re[j]=t;t=im[i];im[i]=im[j];im[j]=t;}}
    fft_run(m,c->tw,re,im);
}
/* re + i im holds FFT(L + iR): split into the two real signals' spectra, bins 0..n */
static void split(const Part *c,float *X){
    int n=c->n,m=2*n-1,row=ROW(c);const float *r=c->re,*i=c->im;float *a=X,*b=X+row,*p=X+2*row,*q=X+3*row;
    for(int k=0;k<=n;k++){int j=(2*n-k)&m;a[k]=.5f*(r[k]+r[j]);b[k]=.5f*(i[k]-i[j]);p[k]=.5f*(i[k]+i[j]);q[k]=.5f*(r[j]-r[k]);}
}
static void part_free(Part *c){free(c->tw);free(c->re);free(c->im);free(c->last[0]);free(c->last[1]);free(c->H);free(c->X);free(c->Y);}
static int part(Part *c,const float *hl,const float *hr,int len,int n){
    c->n=n;c->parts=(len+n-1)/n;size_t sz=(size_t)c->parts*4*ROW(c);int m=2*n;
#define NEW(f,k) if(!(c->f=calloc(k,sizeof(float))))return 0;
    NEW(tw,4*m)NEW(re,m)NEW(im,m)NEW(last[0],n)NEW(last[1],n)NEW(H,sz)NEW(X,sz)NEW(Y,4*ROW(c))
    float *t=c->tw;for(int h=__builtin_ctz(m)&1?2:1;h<m;h<<=2){for(int q=0;q<3;q++)for(int k=0;k<h;k++){double w=PI*k/(2*h)*(q+1);t[(2*q)*h+k]=(float)cos(w);t[(2*q+1)*h+k]=(float)-sin(w);}t+=6*h;}
    for(int p=0;p<c->parts;p++){
        for(int i=0;i<m;i++){int j=p*n+i,in=i<n&&j<len;c->re[i]=in?hl[j]:0;c->im[i]=in?hr[j]:0;}
        fft(c,c->re,c->im);split(c,c->H+(size_t)p*4*ROW(c));
    }
    return 1;
}
static void part_in(Part *c,const float *L,const float *R){   /* overlap-save */
    int n=c->n;size_t z=n*sizeof(float);
    memcpy(c->re,c->last[0],z);memcpy(c->im,c->last[1],z);memcpy(c->re+n,L,z);memcpy(c->im+n,R,z);memcpy(c->last[0],L,z);memcpy(c->last[1],R,z);
    fft(c,c->re,c->im);split(c,c->X+(size_t)c->at*4*ROW(c));memset(c->Y,0,4*ROW(c)*sizeof(float));
}
static void part_mac(Part *c,int from,int to){
    int n=c->n,row=ROW(c);float *Y=c->Y;
    for(int p=from;p<to;p++){
        int q=c->at-p;if(q<0)q+=c->parts;const float *X=c->X+(size_t)q*4*row,*H=c->H+(size_t)p*4*row;
        mac_run(Y,Y+row,X,X+row,H,H+row,n+1);mac_run(Y+2*row,Y+3*row,X+2*row,X+3*row,H+2*row,H+3*row,n+1);
    }
}
static void part_out(Part *c,float *oL,float *oR){
    int n=c->n,row=ROW(c);const float *Y=c->Y;float s=.5f/n;c->at=(c->at+1)%c->parts;
    for(int k=0;k<=n;k++){
        float a=Y[k]*s,b=Y[row+k]*s,p=Y[2*row+k]*s,q=Y[3*row+k]*s;c->re[k]=a-q;c->im[k]=b+p;
        if(k>0&&k<n){c->re[2*n-k]=a+q;c->im[2*n-k]=p-b;}
    }
    fft(c,c->im,c->re);memcpy(oL,c->re+n,n*sizeof(float));memcpy(oR,c->im+n,n*sizeof(float));   /* re and im swapped: the inverse */
}
void conv_free(Conv *c){if(c){part_free(&c->a);part_free(&c->b);free(c->in[0]);free(c->in[1]);free(c->out[0]);free(c->out[1]);free(c);}}
static Conv *conv_full(const float *hl,const float *hr,int len,int n,int big){
    Conv *c=calloc(1,sizeof*c);if(!c)return 0;int head=len>2*big?2*big:len,ok=part(&c->a,hl,hr,head,n);
    if(ok&&len>head){ok=part(&c->b,hl+head,hr+head,len-head,big);for(int i=0;i<2;i++){c->in[i]=calloc(big,sizeof(float));c->out[i]=calloc(big,sizeof(float));ok=ok&&c->in[i]&&c->out[i];}}
    c->n=n;c->big=big;c->total=(len+4*big)/n+1;c->quiet=1<<20;
    if(!ok){conv_free(c);return 0;}
    return c;
}
int conv_quiet(Conv *c){return c->quiet>c->total;}
static void conv_work(Conv *c,const float *L,const float *R,float *oL,float *oR){
    int n=c->n,any=0;size_t z=n*sizeof(float);
    for(int i=0;i<n&&!any;i++)any=fabsf(L[i])+fabsf(R[i])>1e-9f;
    if(any)c->quiet=0;else if(c->quiet<1<<20)c->quiet++;
    if(conv_quiet(c)){memset(oL,0,z);memset(oR,0,z);return;}   /* every block held is zeros by now */
    part_in(&c->a,L,R);part_mac(&c->a,0,c->a.parts);part_out(&c->a,oL,oR);
    if(!c->b.parts)return;
    /* the big blocks: the one completed before this round (in b already) is worked out during it, heard in the next */
    int big=c->big,k=big/n,s=c->step,P=c->b.parts;float *o0=c->out[0]+s*n,*o1=c->out[1]+s*n;
    for(int i=0;i<n;i++){oL[i]+=o0[i];oR[i]+=o1[i];}
    if(s==0){part_in(&c->b,c->in[0],c->in[1]);}
    if(k>2){if(s>0&&s<k-1)part_mac(&c->b,(s-1)*P/(k-2),s*P/(k-2));}else if(s==0)part_mac(&c->b,0,P);
    memcpy(c->in[0]+s*n,L,z);memcpy(c->in[1]+s*n,R,z);
    if(s==k-1){part_out(&c->b,c->out[0],c->out[1]);}
    c->step=s==k-1?0:s+1;
}
/* a half-band low-pass: h[0] = .5, h[+-(2k+1)] = hb[HB+k] = hb[HB-1-k], a Kaiser window of 80 dB */
static double bessel(double x){double s=1,t=1;for(int k=1;k<30;k++){t*=x/(2*k)*x/(2*k);s+=t;}return s;}
static void halfband(float *hb){double sum=0,h[HB];for(int k=0;k<HB;k++){int j=2*k+1;double u=j/(2.0*HB);h[k]=(k&1?-1:1)/(PI*j)*bessel(7.86*sqrt(1-u*u))/bessel(7.86);sum+=2*h[k];}
    for(int k=0;k<HB;k++)hb[HB+k]=hb[HB-1-k]=(float)(h[k]*.5/sum);}
/* n in, n / 2 out; z: the last 4 HB in */
static void down(const Conv *c,float *z,const float *x,float *y,int n){
    float t[4*HB+4096];memcpy(t,z,4*HB*sizeof*t);memcpy(t+4*HB,x,n*sizeof*t);memcpy(z,t+n,4*HB*sizeof*t);
    float ev[2*HB+2048],od[2*HB+2048];for(int i=0;i<2*HB+n/2;i++){ev[i]=t[2*i];od[i]=t[2*i+1];}   /* centre on the evens, the taps on the odds */
    for(int i=0;i<n/2;i++)y[i]=.5f*ev[i+HB];
    for(int k=0;k<2*HB;k++){float h=c->hb[k];const float *o=od+k;for(int i=0;i<n/2;i++)y[i]+=h*o[i];}
}
/* n / 2 in, n out; z: the last 2 HB in */
static void up(const Conv *c,float *z,const float *x,float *y,int n){
    float t[2*HB+2048],o[2048];int m=n/2;memcpy(t,z,2*HB*sizeof*t);memcpy(t+2*HB,x,m*sizeof*t);memcpy(z,t+m,2*HB*sizeof*t);
    memset(o,0,m*sizeof*o);for(int k=0;k<2*HB;k++){float h=2*c->hb[k];const float *q=t+1+k;for(int i=0;i<m;i++)o[i]+=h*q[i];}
    for(int i=0;i<m;i++){y[2*i]=t[HB+i];y[2*i+1]=o[i];}
}
#define HALF_DELAY (4*HB)
Conv *conv_new(const float *hl,const float *hr,int len,int n,double sr){
    if(sr<40000||n>4096||n<512)return conv_full(hl,hr,len,n,BIG);
    Conv t={0};halfband(t.hb);int m=len/2;float *d[2];Conv *c=0;
    for(int i=0;i<2;i++){   /* the response itself at half the rate, 2 x as each sample now stands for two */
        const float *h=i?hr:hl;d[i]=malloc((m+1)*sizeof(float));if(!d[i])break;
        for(int j=0;j<=m;j++){int q=2*j+HALF_DELAY;double y=q<len?.5*h[q]:0;for(int k=0;k<HB;k++){int a=q-2*k-1,b=q+2*k+1;y+=t.hb[HB+k]*((a<len?h[a]:0)+(b<len?h[b]:0));}d[i][j]=(float)(2*y);}
        if(i)c=conv_full(d[0],d[1],m+1,n/2,BIG/2);
        if(i||!d[i])break;
    }
    if(d[0]){free(d[0]);free(d[1]);}
    if(c){c->half=1;memcpy(c->hb,t.hb,sizeof c->hb);}
    return c;
}
void conv_run(Conv *c,const float *L,const float *R,float *oL,float *oR){
    if(!c->half){conv_work(c,L,R,oL,oR);return;}
    int n=2*c->n;float x[2][2048],y[2][2048];
    down(c,c->dn[0],L,x[0],n);down(c,c->dn[1],R,x[1],n);conv_work(c,x[0],x[1],y[0],y[1]);up(c,c->up[0],y[0],oL,n);up(c,c->up[1],y[1],oR,n);
}
/* ---- the pages' impulse responses ---- */
int ir_make(int kind,double sr,int32_t seed,float **hl,float **hr){
    static const double LEN[4]={2.2,1.3,1.3,2.6},FAR[6][2]={{.028,.55},{.061,-.42},{.112,.36},{.171,-.3},{.236,.24},{.33,.15}},NEAR[6][2]={{.011,.8},{.019,-.7},{.031,.62},{.047,-.5},{.066,.45},{.09,.36}};
    int n=(int)(sr*LEN[kind]);float *d[2]={malloc(n*sizeof(float)),malloc(n*sizeof(float))};double e=0;
    if(!d[0]||!d[1]){free(d[0]);free(d[1]);return 0;}
    for(int c=0;c<2;c++){
        double l=0;
        for(int i=0;i<n;i++){
            double t=i/sr,r=rnd01(&seed)*2-1;
            if(kind==IR_TUNNEL_A){double k=fmin(.75,.12+t*.6);l+=(r-l)*(1-k);d[c][i]=(float)(t<.012?0:l*exp(-t*3.1));}
            else if(kind==IR_TUNNEL_B){l+=(.55*exp(-t*1.9)+.03)*(r-l);d[c][i]=(float)(l*(exp(-t*2.3)*fmin(1,t*60)*.5));}
            else{l+=(.42*exp(-t*3.2)+.03)*(r-l);d[c][i]=(float)(l*exp(-t*5.2)*fmin(1,t*14)*.22);}
        }
        if(kind!=IR_TUNNEL_A)for(int k=0;k<6;k++){
            const double *tg=kind==IR_TUNNEL_B?NEAR[k]:FAR[k];int j=(int)(tg[0]*(c?1.07:1)*sr);
            for(int q=0;q<40;q++)d[c][j+q]=(float)(d[c][j+q]+tg[1]*exp(-q/7.0)*(q%2?-.3:1)*.35);}
        for(int i=0;i<n;i++)e+=(double)d[c][i]*d[c][i];
    }
    double g=kind==IR_TUNNEL_A?.00125/fmax(sqrt(e/(2.0*n)),.000125)*44100/sr:1/sqrt(e/2);   /* normalize: Chrome's own rule; else the page's */
    for(int c=0;c<2;c++)for(int i=0;i<n;i++)d[c][i]=(float)(d[c][i]*g);
    *hl=d[0];*hr=d[1];return n;
}
