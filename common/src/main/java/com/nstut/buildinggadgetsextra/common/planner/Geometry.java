package com.nstut.buildinggadgetsextra.common.planner;

import java.util.*;

/** Local coordinates. Y is the extrusion axis before orientation. Zero thickness means solid. */
public final class Geometry {
    public enum Shape { LINE, WALL, RAMP, ELLIPSE, CYLINDER, ELLIPSOID, PYRAMID, CONE, ARC, PATH, BEZIER }
    private final LinkedHashSet<PlanPos> cells = new LinkedHashSet<>();
    private final MirrorAxis axis;
    private final int limit;
    private int work = 1048576;

    private Geometry(MirrorAxis axis, int limit) {
        if (limit < 1 || limit > 65536) throw new IllegalArgumentException("Invalid plan budget");
        this.axis = Objects.requireNonNull(axis);
        this.limit = limit;
    }

    private void add(int x, int y, int z) {
        if (--work < 0) throw new IllegalArgumentException("Subdivision budget exceeded");
        cells.add(axis == MirrorAxis.X ? new PlanPos(y,x,z)
                : axis == MirrorAxis.Z ? new PlanPos(x,z,y) : new PlanPos(x,y,z));
        if (cells.size() > limit) throw new IllegalArgumentException("Plan exceeds " + limit);
    }

    public static int snap(int value, int origin, int step) {
        if (step < 1 || step > 128) throw new IllegalArgumentException("Grid must be 1..128");
        return Math.toIntExact(origin + Math.floorDiv((long)value - origin + step / 2, step) * step);
    }

    public static List<PlanPos> generate(Shape shape, int w, int h, int d, int shell,
                                         MirrorAxis axis, List<PlanPos> points, int limit) {
        Geometry g = new Geometry(axis, limit);
        if (w < 1 || h < 1 || d < 1 || Math.max(w,Math.max(h,d)) > 128 || shell < 0 || shell > 64)
            throw new IllegalArgumentException("Dimensions 1..128, thickness 0..64");
        if (shape == Shape.PATH || shape == Shape.BEZIER || shape == Shape.LINE || shape == Shape.WALL) {
            if (points.isEmpty() && (shape == Shape.LINE || shape == Shape.WALL))
                points = Arrays.asList(PlanPos.ZERO,new PlanPos(w-1,shape == Shape.LINE ? h-1 : 0,d-1));
            if (points.size() < 2 || points.size() > 16 || (shape == Shape.BEZIER && (points.size()<3 || points.size()>4)))
                throw new IllegalArgumentException("Use 2..16 points or 3..4 Bezier controls");
            for (PlanPos p : points) for (MirrorAxis a : MirrorAxis.values())
                if (Math.abs((long)p.coordinate(a)) > 128) throw new IllegalArgumentException("Point outside ±128");
            int width = shape == Shape.LINE || shape == Shape.WALL ? 1 : w;
            int height = shape == Shape.LINE ? 1 : h;
            PlanPos prev = points.get(0);
            int steps = shape == Shape.BEZIER ? 1024 : points.size()-1;
            for (int i=1; i<=steps; i++) {
                PlanPos next = shape == Shape.BEZIER ? bezier(points,(double)i/steps) : points.get(i);
                g.segment(prev,next,width,height);
                prev = next;
            }
        } else if (shape == Shape.ARC) {
            PlanPos prev = new PlanPos(w,0,0);
            for (int i=1;i<=720;i++) {
                double angle = Math.PI*i/720;
                PlanPos next = new PlanPos((int)Math.round(w*Math.cos(angle)),0,(int)Math.round(d*Math.sin(angle)));
                g.segment(prev,next,Math.max(1,shell),h);
                prev=next;
            }
        } else if (shape == Shape.RAMP) {
            for (int z=0;z<d;z++) {
                int top = (int)Math.round((double)z*(h-1)/Math.max(1,d-1));
                for (int x=0;x<w;x++) for (int y=shell==0?0:Math.max(0,top-shell+1);y<=top;y++) g.add(x,y,z);
            }
        } else {
            if (shape == Shape.ELLIPSE) h=1;
            if ((long)w*h*d > g.work) throw new IllegalArgumentException("Scan exceeds budget");
            for (int y=0;y<h;y++) for (int x=0;x<w;x++) for (int z=0;z<d;z++) {
                double scale = shape==Shape.CONE || shape==Shape.PYRAMID ? (double)(h-y)/h : 1;
                double rx=Math.max(Math.min(1,w/2.0),w*scale/2), rz=Math.max(Math.min(1,d/2.0),d*scale/2);
                double dx=x-(w-1)/2.0, dy=y-(h-1)/2.0, dz=z-(d-1)/2.0;
                if (!inside(shape,dx,dy,dz,rx,h/2.0,rz)) continue;
                if (shell>0 && (shape==Shape.ELLIPSE || shape==Shape.ELLIPSOID || (y>=shell && y<h-shell))
                        && inside(shape,dx,dy,dz,rx-shell,h/2.0-shell,rz-shell)) continue;
                g.add(x,y,z);
            }
        }
        return new ArrayList<>(g.cells);
    }

    private static boolean inside(Shape s,double x,double y,double z,double a,double b,double c) {
        if (a<=0 || c<=0 || (s==Shape.ELLIPSOID && b<=0)) return false;
        if (s==Shape.PYRAMID) return Math.abs(x)<=a && Math.abs(z)<=c;
        return x*x/(a*a)+z*z/(c*c)+(s==Shape.ELLIPSOID?y*y/(b*b):0)<=1;
    }

    private static PlanPos bezier(List<PlanPos> p,double t) {
        return new PlanPos(curve(p,t,MirrorAxis.X),curve(p,t,MirrorAxis.Y),curve(p,t,MirrorAxis.Z));
    }

    private static int curve(List<PlanPos> p,double t,MirrorAxis axis) {
        double[] a = new double[p.size()];
        for(int i=0;i<a.length;i++) a[i]=p.get(i).coordinate(axis);
        for(int n=a.length-1;n>0;n--) for(int i=0;i<n;i++) a[i]+=(a[i+1]-a[i])*t;
        return (int)Math.round(a[0]);
    }

    // Connect rounded samples with face-adjacent steps, including vertical/degenerate spans.
    private void segment(PlanPos a,PlanPos b,int width,int height) {
        int x=a.x(),y=a.y(),z=a.z();
        int dx=b.x()-x,dy=b.y()-y,dz=b.z()-z;
        int n=Math.max(1,Math.max(Math.abs(dx),Math.max(Math.abs(dy),Math.abs(dz))));
        for(int i=0;i<=n;i++) {
            double t=(double)i/n;
            int nx=a.x()+(int)Math.round(dx*t),ny=a.y()+(int)Math.round(dy*t),nz=a.z()+(int)Math.round(dz*t);
            if (nx!=x) section(x=nx,y,z,width,height);
            if (ny!=y) section(x,y=ny,z,width,height);
            if (nz!=z || i==0) section(x,y,z=nz,width,height);
        }
    }

    private void section(int x,int y,int z,int width,int height) {
        for(int i=0;i<width;i++) for(int j=0;j<height;j++) add(x+i,y+j,z);
    }
}
