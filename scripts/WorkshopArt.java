import com.nstut.buildinggadgetsextra.common.planner.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Run from repository root after :common:classes with java -cp common/build/classes/java/main scripts/WorkshopArt.java */
class WorkshopArt {
    static final Path DIR=Paths.get("common/src/main/resources/assets/buildinggadgetsextra/textures/gui/workshop");
    static final int MINT=0x72F2CA, SKY=0x85CCFF, GOLD=0xFFCB72, PINK=0xE8ADFF;
    static final int SIZE=192, SAMPLES=4;
    static BufferedImage image;
    static Graphics2D g;

    static void begin() {
        image=new BufferedImage(SIZE*SAMPLES,SIZE*SAMPLES,BufferedImage.TYPE_INT_ARGB_PRE);
        g=image.createGraphics();
        g.scale(SIZE*SAMPLES/48.0,SIZE*SAMPLES/48.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(3.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    }
    static void save(String name) throws Exception {
        g.dispose();
        // Average premultiplied samples so transparent pixels cannot darken the edge.
        BufferedImage out=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_ARGB);
        for (int y=0;y<SIZE;y++) for (int x=0;x<SIZE;x++) {
            int a=0,r=0,g=0,b=0;
            for (int j=0;j<SAMPLES;j++) for (int i=0;i<SAMPLES;i++) {
                int c=image.getRGB(x*SAMPLES+i,y*SAMPLES+j), alpha=c>>>24;
                a+=alpha; r+=alpha*((c>>16)&255); g+=alpha*((c>>8)&255); b+=alpha*(c&255);
            }
            if(a>0) out.setRGB(x,y,((a+SAMPLES*SAMPLES/2)/(SAMPLES*SAMPLES)<<24)|(r/a<<16)|(g/a<<8)|b/a);
        }
        // Give transparent neighbors the same RGB as their edge for linear filtering.
        for (int y=1;y<SIZE-1;y++) for (int x=1;x<SIZE-1;x++) {
            if ((out.getRGB(x,y)>>>24)!=0) continue;
            int best=0;
            for(int j=-1;j<=1;j++) for(int i=-1;i<=1;i++) {
                int c=out.getRGB(x+i,y+j);
                if((c>>>24)>(best>>>24)) best=c;
            }
            out.setRGB(x,y,best&0xFFFFFF);
        }
        ImageIO.write(out,"png",DIR.resolve(name+".png").toFile());
        Files.writeString(DIR.resolve(name+".png.mcmeta"),
                "{\"texture\":{\"blur\":true,\"clamp\":true}}\n");
    }
    static void face(Color color,int... pts) {
        Polygon p=new Polygon();
        for(int i=0;i<pts.length;i+=2)p.addPoint(pts[i],pts[i+1]);
        g.setColor(color);g.fill(p);
        g.draw(p); // Slight same-color overlap seals the seams between faces.
    }
    static void model(String name,List<PlanPos> cells,int tint) throws Exception {
        begin();
        cells.sort(Comparator.comparingInt(p->p.x()+p.z()+p.y()));
        int minX=999,maxX=-999,minY=999,maxY=-999;
        for(PlanPos p:cells) {
            int x=10*(p.x()-p.z()), y=5*(p.x()+p.z())-11*p.y();
            minX=Math.min(minX,x-10);maxX=Math.max(maxX,x+10);
            minY=Math.min(minY,y-5);maxY=Math.max(maxY,y+16);
        }
        double scale=44.0/Math.max(maxX-minX,maxY-minY);
        g.translate(24,24);g.scale(scale,scale);g.translate(-(minX+maxX)/2.0,-(minY+maxY)/2.0);
        g.setStroke(new BasicStroke(0.18f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        int i=0;
        for(PlanPos p:cells) {
            int x=10*(p.x()-p.z()),y=5*(p.x()+p.z())-11*p.y();
            Color c=new Color(tint==0?new int[]{GOLD,PINK,SKY,MINT}[i++%4]:tint);
            if(tint!=0 && (p.x()+p.y()+p.z())%2==0)
                c=new Color(Math.round(c.getRed()*0.95f),Math.round(c.getGreen()*0.95f),Math.round(c.getBlue()*0.95f));
            face(c.darker(),x-10,y,x,y+5,x,y+16,x-10,y+11);
            face(c.darker().darker(),x+10,y,x,y+5,x,y+16,x+10,y+11);
            face(c,x-10,y,x,y-5,x+10,y,x,y+5);
        }
        save(name);
    }
    static void icon(String name,int tint,String... strokes) throws Exception {
        begin();g.setColor(new Color(tint));
        for(String line:strokes) {
            if(line.startsWith("*")){g.setColor(new Color(0xF4F9FF));line=line.substring(1);}
            int[] v=Arrays.stream(line.split(" ")).mapToInt(Integer::parseInt).toArray();
            if(v.length==3)g.drawOval(v[0]-v[2],v[1]-v[2],v[2]*2,v[2]*2);
            else {
                java.awt.geom.Path2D path=new java.awt.geom.Path2D.Double();
                path.moveTo(v[0],v[1]);
                for(int i=2;i<v.length;i+=2) path.lineTo(v[i],v[i+1]);
                g.draw(path);
            }
        }
        save(name);
    }
    public static void main(String[] args) throws Exception {
        Files.createDirectories(DIR);
        for(Geometry.Shape s:Geometry.Shape.values()) {
            int w=7,h=5,d=7;
            List<PlanPos> pts=new ArrayList<>();
            switch(s) {
                case LINE: h=d=1;break;
                case WALL: d=1;break;
                case ARC: w=d=4;h=1;break;
                case ELLIPSOID: h=7;break;
                case PATH: case BEZIER:
                    w=d=h=1;
                    pts.add(PlanPos.ZERO);
                    pts.add(new PlanPos(3,s==Geometry.Shape.PATH?0:7,s==Geometry.Shape.PATH?3:0));
                    pts.add(new PlanPos(6,0,0));break;
                default:break;
            }
            model(s.name().toLowerCase(Locale.ROOT),Geometry.generate(s,w,h,d,0,MirrorAxis.Y,pts,2000),
                    s.ordinal()<3?SKY:s.ordinal()<6?MINT:s.ordinal()<8?GOLD:PINK);
        }
        model("palette",new ArrayList<>(Arrays.asList(PlanPos.ZERO,new PlanPos(1,0,0),new PlanPos(0,0,1),new PlanPos(1,0,1))),0);
        model("cube",new ArrayList<>(Arrays.asList(PlanPos.ZERO)),MINT);
        icon("grid",SKY,"8 8 40 8 40 40 8 40 8 8","8 24 40 24","24 8 24 40");
        icon("move",SKY,"24 5 24 43","5 24 43 24","18 11 24 5 30 11","18 37 24 43 30 37","11 18 5 24 11 30","37 18 43 24 37 30");
        icon("lock",GOLD,"9 21 39 21 39 40 9 40 9 21","14 21 14 12 19 6 29 6 34 12 34 21","*24 28 24 33");
        icon("pin",GOLD,"24 41 10 23 10 14 17 6 31 6 38 14 38 23 24 41","*24 18 5");
        icon("target",MINT,"24 24 14","24 4 24 15","24 33 24 44","4 24 15 24","33 24 44 24");
        icon("air",SKY,"11 36 5 31 5 24 11 19 16 19 19 11 28 9 34 14 35 20 42 24 42 31 37 36 11 36");
        icon("remove",0xFF947E,"11 11 37 37","37 11 11 37");
        icon("filter",MINT,"5 9 43 9 29 25 29 36 19 41 19 25 5 9");
        icon("tools",GOLD,"7 37 27 17 31 21 11 41 7 37","*13 12 19 6 41 28 35 34 13 12");
        icon("files",SKY,"5 38 5 10 18 10 23 15 40 15 40 22","5 38 11 22 44 22 38 38 5 38");
        icon("search",SKY,"20 20 14","30 30 43 43");
        icon("eye",SKY,"3 24 12 14 24 10 36 14 45 24 36 34 24 38 12 34 3 24","*24 24 6");
        icon("check",MINT,"6 23 18 35 42 10");
        icon("undo",SKY,"15 7 5 17 15 27","6 17 32 17 40 24 40 32 33 39 24 39");
        icon("redo",SKY,"33 7 43 17 33 27","42 17 16 17 8 24 8 32 15 39 24 39");
        icon("save",MINT,"7 6 33 6 41 14 41 41 7 41 7 6","16 6 16 17 31 17 31 6","*15 40 15 27 33 27 33 40");
        icon("load",SKY,"24 5 24 30","14 20 24 30 34 20","*6 31 6 40 42 40 42 31");
        icon("stamp",PINK,"6 10 27 10 27 31 6 31 6 10","*34 17 42 17 42 39 20 39 20 36");
        icon("rotate",GOLD,"37 15 28 7 17 8 8 16 8 30 17 39 30 39 39 31","40 5 40 18 27 18");
        icon("crop",SKY,"13 4 13 35 44 35","4 13 35 13 35 44");
        icon("pivot",MINT,"20 8 8 8 8 20","28 8 40 8 40 20","8 28 8 40 20 40","40 28 40 40 28 40","*24 24 5");
        icon("family",GOLD,"5 39 5 28 16 28 16 17 28 17 28 6 41 6 41 39 5 39");
        icon("swap",PINK,"6 15 41 15 32 6","*42 33 7 33 16 42");
        icon("energy",GOLD,"28 4 9 27 22 27 18 44 39 20 25 20 28 4");
        icon("star",GOLD,"24 4 30 17 44 19 34 29 36 43 24 36 12 43 14 29 4 19 18 17 24 4");
        icon("show",SKY,"8 8 40 8 40 40 8 40 8 8","*15 17 33 17","15 24 33 24","15 31 26 31");
        icon("limits",MINT,"6 12 42 12","6 24 42 24","6 36 42 36","*16 8 16 16","32 20 32 28","21 32 21 40");
        icon("axis",PINK,"24 5 24 27 6 38","24 27 42 38","18 11 24 5 30 11");
        icon("chain",SKY,"15 21 6 30 6 37 12 42 18 42 27 33","21 15 30 6 37 6 42 11 42 18 33 27","*15 33 33 15");
        icon("tag",GOLD,"15 7 10 41","35 7 30 41","5 17 43 17","5 31 43 31");
    }
}
