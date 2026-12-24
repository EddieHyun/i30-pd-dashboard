/* "엔진음 합성기": its Bang and EngineCore (synth_a.html), the vehicle physics left out (lap.c). */
#include "synth.h"
typedef struct{
    int n;double fire[12];int coll[12];const char *id;
    double idle,limit,header;int hasUneq;double uneq[4],intake,body[3][3],soft,lope,miss,cross,shift,whine[2],trim,def[A_N];
    struct{int one,n;double run,yc,sec,asym,cf,x,lp,steep,tail,muff,hp,rad,nlp,val,g[2],t[2],k;}b;
}Eng;
/* order: the firing order, cylinders 1.., evenly gap degrees apart; left: the left bank's cylinders (bits) */
#define DEF(pipe,muf,une,rou,pop,tur,exh,inl,mec) {pipe,muf,une,rou,pop,tur,exh,inl,mec}
static const struct{int order[12],gap,left;}ORD[A_ENGINES]={
    {{1,3,4,2},180,0},{{1,3,2,4},180,0},{{1,5,3,6,2,4},120,0},{{1,8,4,3,6,5,7,2},90,0x55},{{1,5,3,7,4,8,2,6},90,0x0f},
    {{1,6,5,10,2,7,3,8,4,9},72,0x1f},{{1,12,5,8,3,10,6,7,2,11,4,9},60,0x3f},{{1,2},0,0}};
static Eng E[A_ENGINES]={
    {4,{0},{0},"i4t",850,7000,.42,0,{0},210,{{120,1.2,.5},{430,2,.6},{1300,2.5,.35}},1.15,.03,.02,0,.1,{21.3,.01},1,DEF(2.6,.5,.25,1,.7,.8,1,.6,.6),
        {1,4,.84,1.9,1.3,0,0,0,4600,.5,.24,.3,62,.6,600,.8,{14.1,4.1},{-1.2,3},1}},
    {4,{0},{0},"b4",780,7200,.75,1,{.5,-.35,.5,-.35},190,{{95,1.4,.8},{300,2,.5},{900,2,.3}},1.2,.04,.04,0,.13,{19.7,.012},1,DEF(3,.45,1,1,.5,.5,1,.6,.6),
        {1,4,.795,1.55,1.85,0,0,0,4200,.65,.24,.34,70,.15,2600,.8,{11.4,1.4},{.3,2.4},1.4}},
    {6,{0},{0},"i6",800,8000,.5,0,{0},260,{{180,1.5,.4},{620,2.5,.8},{1700,3,.5}},.95,.015,.01,0,.12,{23.1,.01},1,DEF(2.4,.38,.25,1,.5,0,1,.9,.6),
        {0,3,.493,1.4,1.05,.05,.27,.4,8200,.65,.32,.3,110,.4,1400,.8,{17.4,17},{-.7,-1.1},1}},
    {8,{0},{0},"v8x",680,6500,.6,0,{0},150,{{75,1.4,.9},{210,1.8,.7},{760,2,.35}},1.1,.05,.05,.12,.15,{18.3,.01},1.9,DEF(3.2,.42,.4,1,.6,0,1,.6,.6),
        {0,4,.915,2.05,1.43,.15,.17,.14,7600,.45,.7,.24,125,.7,700,.8,{26.5,20.1},{-3.2,1},1.33}},
    {8,{0},{0},"v8f",950,9000,.45,0,{0},330,{{240,1.5,.4},{820,2.4,.9},{2300,3,.6}},.85,.02,.01,.3,.05,{27.7,.014},2.0,DEF(1.8,.25,.25,1,.7,0,1,.8,.6),
        {0,4,.468,1.45,1.7,.2,.63,.06,10000,.6,.3,.14,100,.5,620,.8,{16.1,13.8},{-.8,-.4},.86}},
    {10,{0},{0},"v10",3800,18000,.34,0,{0},620,{{480,1.5,.4},{1500,2.2,.9},{3400,3,.6}},.7,.03,.02,.35,.03,{11.3,.03},1.7,DEF(.8,0,.25,1,.8,0,1,.7,.8),
        {0,5,.294,2.3,.5,.3,.52,.05,8800,1.25,.22,0,240,.7,1300,.8,{20.7,16.9},{-5.3,-3.2},.56}},
    {12,{0},{0},"v12",900,8800,.48,0,{0},300,{{200,1.5,.4},{700,2.2,.8},{1900,3,.6}},.85,.012,.005,.22,.06,{25.9,.01},2.1,DEF(2.1,.28,.25,1,.5,0,1,.8,.6),
        {0,6,.695,2.25,1.4,.22,.33,.22,5600,.55,.18,.14,150,.35,900,.8,{26.9,14.5},{-1.6,4.7},1.1}},
    {2,{0,315},{0},"vt",850,5800,.55,0,{0},140,{{85,1.4,.9},{260,2,.7},{1100,2,.35}},1,.05,.04,0,.15,{15.1,.008},.9,DEF(1.2,.3,.25,1,.7,0,1,.6,.6),
        {1,2,.7,1.6,1.1,0,0,0,5200,.6,.5,.2,75,.6,700,.8,{15,11},{-1,1},1}}};
float TANH_T[258];double SIN_T[257];
void tables_init(void){
    static int done;if(done)return;done=1;
    for(int i=0;i<258;i++)TANH_T[i]=(float)tanh(i/32.0);for(int i=0;i<257;i++)SIN_T[i]=sin(2*PI*i/256);
}
static void tables(void){
    static int done;if(done)return;tables_init();
    for(int e=0;e<A_ENGINES;e++)for(int i=0;i<E[e].n;i++){
        if(ORD[e].gap)E[e].fire[ORD[e].order[i]-1]=i*ORD[e].gap;
        if(ORD[e].left)E[e].coll[i]=ORD[e].left>>i&1?0:1;}
    done=1;
}
Spec a_spec(int e){Spec s={E[e].idle,E[e].limit,E[e].shift};return s;}
void a_default(int e,double *t){memcpy(t,E[e].def,sizeof E[e].def);}

/* ---- Bang: unburnt fuel going off in the exhaust ---- */
typedef struct{double z[40],p,pn,fuel,sr;int32_t seed;int w,live,side,hits;float fwd[2][4096],bwd[2][4096],run[2][1024],ch[4][2][1024];}Bang;
static void hit(Bang *b,double power){
    if(b->live<=0){memset(b->z,0,sizeof b->z);b->pn=0;memset(b->fwd,0,sizeof b->fwd);memset(b->bwd,0,sizeof b->bwd);memset(b->run,0,sizeof b->run);memset(b->ch,0,sizeof b->ch);}
    b->hits++;b->p+=power;b->side=rnd1(&b->seed)<0?0:1;b->live=(int)(b->sr*.6);
}
static double br(Bang *b){return rnd1(&b->seed)*.5+.5;}
static void when(Bang *b,int ev,double amt,double n,double dt,double thr,int over,int cut){
    if(ev==EV_UP){if(n>.55&&br(b)<(.35+.6*amt)*fmin(1,amt*4))hit(b,.35+.6*amt*br(b));return;}
    if(ev==EV_LIM){if(br(b)<.45*amt)hit(b,.3+.5*br(b));return;}
    b->fuel=fmax(0,fmin(1,b->fuel+dt*(over||cut?-.55:1.6*thr*n)));
    if(over&&n>.32&&b->fuel>.04&&br(b)<dt*26*amt*fmin(1,b->fuel*1.6)*n){double r=br(b),p=.25+r*br(b);hit(b,p);b->fuel-=.05+.05*p;}
}
static double lpk(double f,double sr){return 1-exp(-6.2832*fmin(f,sr*.45)/sr);}
static void bang_render(Bang *B,const Eng *e,double len,double muffd,double vol,double n,float *L,float *R){
    memset(L,0,BLOCK*sizeof*L);memset(R,0,BLOCK*sizeof*R);
    if(B->live<=0)return;
    B->live-=BLOCK;
    double sr=B->sr,*z=B->z;
    double mu=clampd(e->b.muff+muffd,0,1),c=500,D=clampd(e->b.sec*len/c*sr,24,3900),K1=2.0*e->b.n/(e->b.n+e->b.yc),K2=2*e->b.yc/(e->b.n+e->b.yc);
    int Dr=(int)(2*e->b.run/555*sr);if(Dr>1000)Dr=1000;
    double aP=1-exp(-1/(.0009*sr)),dP=exp(-1/(.0024*sr)),dN=exp(-1/(.010*sr)),a1=lpk(e->b.nlp,sr),a2=lpk(260,sr),a3=lpk(6500,sr),aL=lpk(e->b.lp,sr),aR=lpk(5200,sr),
        aM=lpk(11000*pow(1-mu,2.2)+520,sr),aH=lpk(e->b.hp,sr),aT=lpk(700,sr);
    double cm[2][4]={{.205,.325,.470,2*e->b.tail*len},{.185,.355,.430,2.13*e->b.tail*len}};int cd[2][4];
    for(int b=0;b<2;b++)for(int q=0;q<4;q++)cd[b][q]=clampi((int)(cm[b][q]/430*sr),2,1000);
    double mr=.30+.12*mu,st=e->b.steep*9*sr/48000,x01=clampd((n-.35)/.65,0,1),
        G=pow(10,(e->b.g[0]+(e->b.g[1]-e->b.g[0])*x01)/20),T=pow(10,(e->b.t[0]+(e->b.t[1]-e->b.t[0])*x01)/20),u[2]={0,0},o[2]={0,0};
    for(int s=0;s<BLOCK;s++){
        int w=B->w;
        z[0]+=a1*(rnd1(&B->seed)-z[0]);z[1]+=a2*(z[0]-z[1]);z[2]+=a3*(z[0]-z[1]-z[2]);
        z[3]+=aP*(B->p-z[3]);double v=z[3]*3+B->pn*z[2]*2.6*.75;
        B->pn=B->pn*dN+B->p*.0075;B->p*=dP;
        for(int b=0;b<(e->b.one?1:2);b++){
            double *q=z+4+b*8;float *F=B->fwd[b],*Bw=B->bwd[b],*U=B->run[b];double d=D*(b?1+e->b.asym:1);
            double rp=d-st*clampd(q[0],-1.2,2.2);int ri=(int)rp;double f=rp-ri,y=F[(w-ri)&4095]*(1-f)+F[(w-ri-1)&4095]*f;q[0]+=.25*(y-q[0]);
            double back=Bw[(w-(int)d)&4095],run=U[(w-Dr)&1023],J=K1*run+K2*back;
            q[1]+=aL*(J-back+v*(b==B->side?1:.25)-q[1]);F[w&4095]=(float)q[1];
            q[2]+=.62*(J-run-q[2]);U[w&1023]=(float)(q[2]*e->b.val);
            q[3]+=aR*(y-q[3]);Bw[w&4095]=(float)(-.46*q[3]);u[b]=y+.46*q[3];
        }
        double u0=u[0];if(e->b.one)u[1]=u0;else{u[0]=u0*(1-e->b.x)+u[1]*e->b.x;u[1]=u[1]*(1-e->b.x)+u0*e->b.x;}
        for(int b=0;b<2;b++){
            double *q=z+20+b*8;int i=w&1023,*ed=cd[b];
            double a=u[b]+mr*B->ch[0][b][(w-ed[0])&1023],h=u[b]-mr*B->ch[1][b][(w-ed[1])&1023],g=u[b]+mr*B->ch[2][b][(w-ed[2])&1023];
            B->ch[0][b][i]=(float)(a*.92);B->ch[1][b][i]=(float)(h*.92);B->ch[2][b][i]=(float)(g*.92);
            q[0]+=aM*((a+h+g)*.3333-q[0]);q[1]+=aM*(q[0]-q[1]);
            double y=q[1]+.34*B->ch[3][b][(w-ed[3])&1023];B->ch[3][b][i]=(float)(y*.9);
            q[2]+=aH*(y-q[2]);o[b]=(y-q[2]+e->b.rad*(y-q[3]))*(1-.62*mu);q[3]=y;
        }
        double o0=o[0];o[0]=o0*.95;o[1]+=o0*e->b.cf;
        for(int b=0;b<2;b++){
            double y=o[b]*G,*q=z+36+b;*q+=aT*(y-*q);y=(*q+(y-*q)*T)*1.1+.05;
            y=(y/(1+fabs(y))-.0476)*.938*1.5;y*=vol/(1+.42*fabs(y));if(b)R[s]=(float)(R[s]+y);else L[s]=(float)(L[s]+y);
        }
        B->w=(w+1)&0xfffffff;
    }
}

/* ---- EngineCore ---- */
typedef struct{double s,q,i,j,lp,d,one,dT;int w;float buf[4096];}Cyl;
typedef struct{double d,dT,lp;int w;float buf[16384];}Pipe;
typedef struct{float a[4096];int w;double l1,l2,x,d;}Muff;
typedef struct{double a,b;}Bp;
typedef struct{double g,k,d;}Bk;
struct A{
    double sr,phase,due,tick,tPh,wPh,gain,next[12];int32_t seed;int id,two;const Eng *e;double t[A_N],amt;
    Cyl cyl[12];Pipe pipe[2];Muff mb[2];Bp body[2][3],i1,i2,m,tb,v,st;double sPh;double hx[2],hy[2];Bang bang;
};
A *a_new(double sr){tables();A *a=calloc(1,sizeof*a);if(!a)return 0;a->sr=sr;a->seed=1;a->id=-1;a->bang.sr=sr;a->bang.seed=0x3c6ef35;return a;}
void a_free(A *a){free(a);}
double a_phase(A *a){return a->phase;}
int a_now(A *a){return a->id;}
void a_seed(A *a,int32_t core,int32_t bang){a->seed=core;a->bang.seed=bang;}
void a_load(A *a,int id,const double *t){
    int same=a->id==id;const Eng *e=a->e=&E[id];double sr=a->sr,c=520;int n=e->n;
    if(!same){
        a->id=id;memset(a->cyl,0,sizeof a->cyl);memset(a->pipe,0,sizeof a->pipe);memset(a->mb,0,sizeof a->mb);
        memset(a->body,0,sizeof a->body);Bp z={0,0};a->i1=a->i2=a->m=a->tb=a->v=a->st=z;a->hx[0]=a->hx[1]=a->hy[0]=a->hy[1]=0;a->gain=0;
        int32_t s=a->bang.seed;int q=a->bang.hits;memset(&a->bang,0,sizeof a->bang);a->bang.sr=sr;a->bang.seed=s;a->bang.hits=q;
        a->due=0;a->two=0;for(int i=0;i<n;i++){a->next[i]=e->fire[i]/720;a->two|=e->coll[i];}
    }
    memcpy(a->t,t,sizeof a->t);
    for(int i=0;i<n;i++){
        double odd=e->hasUneq?e->uneq[i]:(double)((i*7)%n)/n-.5,L=e->header*(1+odd*t[A_UNEVEN]*(e->hasUneq?2:1.2));
        a->cyl[i].dT=fmax(4,2*L/c*sr);if(!same)a->cyl[i].d=a->cyl[i].dT;   /* one = d / 2 (the page's two lines), at least 1 */
        a->cyl[i].one=fmax(1,L/c*sr);
    }
    for(int i=0;i<2;i++){a->pipe[i].dT=fmin(16000,2*t[A_PIPE]*(1+i*.035)/c*sr);if(!same)a->pipe[i].d=a->pipe[i].dT;}
    a->amt=t[A_POPS]*e->b.k;
}
static inline double bp(Bp *s,double x,const Bk *k){
    double v1=(s->a+k->g*(x-s->b))*k->d,v2=s->b+k->g*v1;s->a=2*v1-s->a;s->b=2*v2-s->b;return v1*k->k;
}
static Bk bk(double sr,double f,double q){Bk r;r.g=tan(PI*fmin(f,sr*.45)/sr);r.k=1/q;r.d=1/(1+r.g*(r.g+r.k));return r;}
/* A delay moved by a slider: 0.4 samples per sample at most (the page jumped there, a click). Standing still: untouched. */
static inline double glide(double d,double to){double x=to-d;return x==0?d:d+(x>.4?.4:x<-.4?-.4:x);}
void a_render(A *a,const Frame *f,float *L,float *R,float *PL,float *PR){
    const Eng *e=a->e;const double *t=a->t;double sr=a->sr;int nCyl=e->n;
    if(f->ev&EV_UP)when(&a->bang,EV_UP,a->amt,f->nUp,0,0,0,0);
    if(f->ev&EV_LIM)when(&a->bang,EV_LIM,a->amt,0,0,0,0,0);
    when(&a->bang,0,a->amt,f->n0,BLOCK/sr,f->on?f->thr:0,f->over,f->cut);
    double rpm=f->rpm,n=rpm/e->limit,step=rpm/120/sr,deg=rpm>0?1/(rpm*6):1,ld=f->thr;
    double ds=exp(-1/(sr*(.0009+20*deg*e->soft))),dq=exp(-1/(sr*(.00005+(3.2-2*ld)*deg*e->soft))),di=exp(-1/(sr*(.001+38*deg)));
    int firing=f->on;double load=firing?.42+.58*pow(ld,.8):.05,jit=t[A_ROUGH]*(.34-.22*fmin(1,ld+n*.4));
    double hl=1-exp(-6.283*(3400+3600*ld)/sr),pl=1-exp(-6.283*1500/sr),open=1-t[A_MUFF],mc=1-exp(-6.283*(420+9500*pow(open,1.6))*(.7+.5*ld)/sr);
    double lv=pow(1.0/nCyl,.5)*1.5;int m1=(int)floor(.0021*sr+.5),m2=(int)floor(.0034*sr+.5);
    double fT=1800+9500*f->boost,gT=rpm>40?1:0;
    Bk kb[3];for(int q=0;q<3;q++)kb[q]=bk(sr,e->body[q][0],e->body[q][1]);
    Bk ki1=bk(sr,e->intake,2.2),ki2=bk(sr,e->intake*2.9,3),km=bk(sr,3400,1.3),kt=bk(sr,fT*.8,2),kv=bk(sr,900+3200*f->bov,1.1),ks=bk(sr,1500,2);
    double dr=(1.5+.5*ld)*lv*(1.7-.7*fmin(1,n*2)),bovA=.75*f->bov*(.75+.25*sin(f->bov*60)),sp2=f->boost*f->boost;
    int nb=a->two?2:1;
    /* The page went sample by sample through the cylinders. They only share the random numbers and the sums, so: the phases
     * and the moments of ignition first (the numbers drawn in the page's order), then each cylinder over the whole block. */
    double NZ[BLOCK],X0[BLOCK],col[2][BLOCK],inA[BLOCK],tk[BLOCK];struct{int s;double g,q;}hits[12][4];int nh[12]={0};
    {
        double p0=a->phase;int32_t sd=a->seed;
        for(int s=0;s<BLOCK;s++){
            double p1=p0+step;int wrap=p1>=1;NZ[s]=rnd1(&sd);tk[s]=-1;X0[s]=p0;
            if(step>0&&(p1>a->due||wrap)){
                double w1=p1-1,due=2;
                for(int i=0;i<nCyl;i++){
                    double at=a->next[i],hitp=p1>at&&p0<=at?p1-at:(wrap&&w1>at?w1-at:-1);
                    if(hitp>=0){
                        double fr=hitp/step,Am=load*(1+rnd1(&sd)*jit);
                        if(f->cut)Am*=f->cold;
                        if(firing&&jit>.1&&rnd1(&sd)>1-e->miss*(1-ld))Am*=.25;
                        if(nh[i]<4){hits[i][nh[i]].s=s;hits[i][nh[i]].g=Am*pow(ds,fr);hits[i][nh[i]++].q=Am*pow(dq,fr);}tk[s]=.6+.4*fabs(rnd1(&sd));
                    }
                    double p=wrap?w1:p1;if(at>=p&&at<due)due=at;
                }
                a->due=due;
            }
            p0=wrap?p1-1:p1;
        }
        a->phase=p0;a->seed=sd;
    }
    memset(col,0,sizeof col);memset(inA,0,sizeof inA);double nx=.09+.13*ld;
    for(int i=0;i<nCyl;i++){
        Cyl *k=&a->cyl[i];double S=k->s,Q=k->q,I=k->i,J=k->j,lp=k->lp,*o=col[e->coll[i]],ia=a->next[i]+.5;float *buf=k->buf;int w=k->w,h=0,moving=k->d!=k->dT;if(ia>=1)ia-=1;
        double rd=8192-k->d,rf=rd-(int)rd,od=8192-k->one,of=od-(int)od;int ri=(int)rd,oi=(int)od;
        for(int s=0;s<BLOCK;s++){
            if(h<nh[i]&&hits[i][h].s==s){S+=hits[i][h].g;Q+=hits[i][h++].q;}
            double p0=X0[s];if(p0<=ia&&p0+step>ia){I+=1;J+=1;}
            S*=ds;Q*=dq;I*=di;J*=dq;
            double x=(S-Q)*(1+NZ[s]*nx);inA[s]+=I-J;
            if(moving){
                k->d=glide(k->d,k->dT);double one=k->d==k->dT?k->one:fmax(1,k->d/2);
                rd=8192-k->d;ri=(int)rd;rf=rd-ri;od=8192-one;oi=(int)od;of=od-oi;
            }
            double back=buf[(w+ri)&4095]*(1-rf)+buf[(w+ri+1)&4095]*rf;
            lp+=(back-lp)*hl;buf[w]=(float)(x-lp*.52);
            o[s]+=buf[(w+oi)&4095]*(1-of)+buf[(w+oi+1)&4095]*of;
            w=(w+1)&4095;
        }
        k->s=S;k->q=Q;k->i=I;k->j=J;k->lp=lp;k->w=w;
    }
    for(int s=0;s<BLOCK;s++){
        a->gain+=(gT-a->gain)*.002;double nz=NZ[s];if(tk[s]>=0)a->tick=tk[s];
        double out[2]={0,0};
        for(int b=0;b<nb;b++){
            Pipe *p=&a->pipe[b];if(p->d!=p->dT)p->d=glide(p->d,p->dT);
            double rd=p->w-p->d+32768;int ri=(int)rd;double rf=rd-ri,back=p->buf[ri&16383]*(1-rf)+p->buf[(ri+1)&16383]*rf;
            p->lp+=(back-p->lp)*pl;
            double x=a->two?col[b][s]*(1-e->cross)+col[1-b][s]*e->cross:col[0][s],y=x-p->lp*.58;p->buf[p->w]=(float)y;p->w=(p->w+1)&16383;
            Muff *m=&a->mb[b];
            double ch=y-.32*t[A_MUFF]*((double)m->a[(m->w-m1)&4095]+m->a[(m->w-m2)&4095]);
            m->a[m->w]=(float)ch;m->w=(m->w+1)&4095;
            m->l1+=(ch-m->l1)*mc;m->l2+=(m->l1-m->l2)*mc;
            double z=m->l2*t[A_MUFF]+m->l1*open;
            m->d=m->d*.9965+z-m->x;double rad=m->d+(z-m->x)*2.2*open;m->x=z;
            double w=rad;for(int q=0;q<3;q++)w+=bp(&a->body[b][q],rad,&kb[q])*e->body[q][2];
            w*=dr*.8;out[b]=tanh_(w+.3*w*w)*(.7+.3*ld);
        }
        if(!a->two)out[1]=out[0];
        double iv=(inA[s]*.8+nz*(.02+inA[s]*.16))*(.06+.94*ld)*lv;
        double intake=(bp(&a->i1,iv,&ki1)*1.5+bp(&a->i2,iv,&ki2)*.9)*(.4+.8*n);
        a->tick*=.9965;a->wPh+=rpm/60*e->whine[0]/sr;if(a->wPh>=1)a->wPh=fmod(a->wPh,1);
        double mech=bp(&a->m,nz*a->tick,&km)*(.10+.12*n)+sin_(6.28318*a->wPh)*e->whine[1]*n*(f->gear?1:.45);
        if(f->crank){a->sPh+=rpm*3.1/sr;if(a->sPh>=1)a->sPh-=1;mech+=(a->sPh-.5)*.10+bp(&a->st,nz,&ks)*.05;}
        double tb=0;a->tPh+=fT/sr;if(a->tPh>=1)a->tPh-=1;
        if(t[A_TURBO]>0){double bt=bp(&a->tb,nz,&kt),bv=bp(&a->v,nz,&kv);tb=t[A_TURBO]*(sin_(6.28318*a->tPh)*.035*sp2+bt*.13*sp2+bv*bovA);}
        double add=intake*t[A_INTAKE]+mech*t[A_MECH]+tb;
        for(int c=0;c<2;c++){
            double ex=out[c]*.68+out[1-c]*.32,y=ex*t[A_EXHAUST]*.8+add;
            a->hy[c]=.9975*a->hy[c]+y-a->hx[c];a->hx[c]=y;
            double o=tanh_(a->hy[c]*1.1*e->trim)*.8*a->gain;
            if(c)R[s]=(float)o;else L[s]=(float)o;
        }
    }
    bang_render(&a->bang,e,t[A_PIPE]/e->def[A_PIPE],t[A_MUFF]-e->def[A_MUFF],t[A_EXHAUST],n,PL,PR);
}
int a_hits(A *a){return a->bang.hits;}
