// Custom screen editor: a layout file <-> the link in its QR code (CustomLayout.unpack reads it on the phone).
// link = I30_TABLES.link + base64url(deflate-raw(file)). The browser's own CompressionStream: no library, no server.
// Also loaded by node in the host tests (tests/layout_qr.cjs): the same code makes the test's QR codes.
var I30_CODEC=(function(){
  function b64url(bytes){
    var a="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_",s="",i;
    for(i=0;i+2<bytes.length;i+=3){var n=bytes[i]<<16|bytes[i+1]<<8|bytes[i+2];s+=a[n>>18&63]+a[n>>12&63]+a[n>>6&63]+a[n&63];}
    if(i<bytes.length){var m=bytes[i]<<16|(i+1<bytes.length?bytes[i+1]<<8:0);s+=a[m>>18&63]+a[m>>12&63]+(i+1<bytes.length?a[m>>6&63]:"");}
    return s;
  }
  function unb64url(s){
    var a="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_",out=[],acc=0,bits=0;
    for(var i=0;i<s.length;i++){var v=a.indexOf(s[i]);if(v<0)throw new Error("bad");acc=acc<<6|v;bits+=6;if(bits>=8){bits-=8;out.push(acc>>bits&255);}}
    return new Uint8Array(out);
  }
  async function pipe(bytes,stream){
    var w=stream.writable.getWriter();w.write(bytes);w.close();
    var r=stream.readable.getReader(),parts=[],n=0;
    for(;;){var x=await r.read();if(x.done)break;parts.push(x.value);n+=x.value.length;}
    var out=new Uint8Array(n),k=0;parts.forEach(function(p){out.set(p,k);k+=p.length;});return out;
  }
  /** The file (a string) as the link. */
  async function pack(file,base){
    var z=await pipe(new TextEncoder().encode(file),new CompressionStream("deflate-raw"));
    return (base||I30_TABLES.link)+b64url(z);
  }
  /** The file in a link (…#d=… or …?d=…), or null. */
  async function unpack(link){
    var m=/[#?&]d=([A-Za-z0-9_-]+)/.exec(link||"");if(!m)return null;
    return new TextDecoder().decode(await pipe(unb64url(m[1]),new DecompressionStream("deflate-raw")));
  }
  /** A layout object as its file: the keys the format has, in its order, defaults left out (the phone reads them back). */
  function file(lay){
    var t=lay.tiles.map(function(x){
      var o={kind:x.kind};if(x.style)o.style=x.style;if(x.kind!=="gear")o.sig=x.sig;o.x=x.x;o.y=x.y;o.w=x.w;o.h=x.h;
      if(x.label)o.label=x.label;if(x.range)o.range=x.range;if(x.warn)o.warn=x.warn;if(x.color)o.color=x.color;return o;});
    return JSON.stringify({format:I30_TABLES.format,v:I30_TABLES.v,name:lay.name||"",grid:{cols:I30_TABLES.limits.cols,rows:I30_TABLES.limits.rows},tiles:t});
  }
  /** The link's QR code (qrcodegen, error correction L, raised when the same size allows), or null when over version 40. */
  function qr(link){try{return qrcodegen.QrCode.encodeText(link,qrcodegen.QrCode.Ecc.LOW);}catch(e){return null;}}
  return {pack:pack,unpack:unpack,file:file,qr:qr,b64url:b64url};
})();
if(typeof module!=='undefined')module.exports=I30_CODEC;
