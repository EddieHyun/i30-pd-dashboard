// LayoutQrTest's web side: the editor's own code (docs/layout/codec.js, qrcodegen.js, tables.js) turns each layout on stdin
// (one JSON layout object a line, as the editor keeps it) into its file, its link and its QR code. Out, per layout:
// "file <json>", "link <link>", "qr <version> <size> <rows of 0/1 joined by />" (or "qr none" past version 40).
global.I30_TABLES=require("../docs/layout/tables.js");
global.qrcodegen=require("../docs/layout/qrcodegen.js");
const codec=require("../docs/layout/codec.js");
(async()=>{
  const lines=require("fs").readFileSync(0,"utf8").split("\n").filter(l=>l.trim());
  for(const l of lines){
    const file=codec.file(JSON.parse(l)),link=await codec.pack(file),q=codec.qr(link);
    console.log("file "+file);console.log("link "+link);
    if(!q){console.log("qr none");continue;}
    const rows=[];for(let y=0;y<q.size;y++){let r="";for(let x=0;x<q.size;x++)r+=q.getModule(x,y)?"1":"0";rows.push(r);}
    console.log("qr "+q.version+" "+q.size+" "+rows.join("/"));
  }
})();
