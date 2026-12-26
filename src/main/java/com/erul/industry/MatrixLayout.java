package com.erul.industry;

/** Local coordinates relative to the axis of the altar. Y grows upwards. */
final class MatrixLayout {
    static final int RADIUS = 23, TOP = 13;
    static String[][] layers() {
        String[][] result = new String[TOP+1][2*RADIUS+1];
        for (int y=0; y<=TOP; y++) for (int z=-RADIUS; z<=RADIUS; z++) {
            StringBuilder row = new StringBuilder();
            for (int x=-RADIUS; x<=RADIUS; x++) row.append(at(x,y,z));
            result[TOP-y][z+RADIUS]=row.toString();
        }
        return result;
    }

    static char at(int x,int y,int z) {
        if (y==0 && x==0 && z==-RADIUS) return '~';
        int a=Math.max(Math.abs(x),Math.abs(z)), b=Math.min(Math.abs(x),Math.abs(z));
        double r=Math.sqrt(a*a+b*b);
        int ring=(int)Math.round(r);
        boolean axis=b==0, diagonal=a==b;
        boolean spoke=b<=1 || a-b<=1;
        // A stepped outer plinth with four access bridges and diagonal outriggers.
        if (y==0) {
            if ((axis && a==21) || (diagonal && a==15)) return 'I';
            if (ring==22 && (b==5 || a-b==6)) return 'H';
            if (ring==22 || ring==23 || (spoke && r>=8 && r<=22)) return 'F';
        }

        // Eight tapered piers. Their projecting capitals carry a broken upper halo.
        int pier=Math.min(Math.max(Math.abs(a-19),b),Math.max(Math.abs(a-13),Math.abs(b-13)));
        if (pier<=1 && y>=1 && y<=12) {
            if (pier==0) return y==12?'I':y==6?'B':y==2 || y==10?'P':'H';
            if (y<=2 || y==10 || y==11) return 'F';
            if (a==19 && b==1 || a==14 && b==13 || a==13 && b==12) return 'F';
        }
        if (y==13 && pier==1 && (r>19.7 || a==14 && b==14)) return 'F';
        if (y==2 && (ring==19 || ring==20)) return 'F';
        if (y==3 && ring==20 && (b==4 || a-b==5)) return 'H';
        if (y==5 && (ring==15 || ring==16)) return (axis || diagonal)?'P':'F';
        if (y==5 && spoke && r>16 && r<=19) return 'F';
        if (y==6 && ring==15 && (b==3 || a-b==4)) return 'I';
        if (y==8 && (ring==12 || ring==13) && !spoke) return 'F';
        if (y==8 && (axis && a==12 || diagonal && a==9)) return 'I';
        if (y==11 && (ring==17 || ring==18) && (b<=5 || a-b<=7)) return 'F';
        if (y==11 && (axis && a==16 || diagonal && a==11)) return 'I';
        if (y==12 && ring==17 && (b==5 || a-b==7)) return 'H';

        // Open Blood Magic altar. Four forked claws, raised diagonal horns and
        // a suspended keystone leave clear sightlines through the centre.
        if (r<10.6) {
            if (y==7 && a==0) return 'M';
            if ((y==1 && ring==8 && spoke) || (y==4 && ring==3) ||
                (y==9 && axis && a==6) || (y==10 && a==5 && b==5) ||
                (y==6 && a+b==1) || (y==11 && ring==8 && b==2)) return 'C';
            if ((y==2 && ring==5 && spoke) || (y==8 && a==6 && b==1) ||
                (y==8 && a==6 && b==6) || (y==5 && axis && a==2)) return 'D';
            if (y==0 && (ring==8 || ring==9 || axis || diagonal)) return 'R';
            if (y==1 && (ring==8 || axis && a>=4)) return 'R';
            if (y==2 && (ring==5 || ring==6 || diagonal && a<=6 && a>=4)) return 'R';
            if (y==3 && ring==5 && b>0) return 'R';
            if (y==4 && (ring==3 || axis && a>=4 && a<=6)) return 'R';
            if (y==5 && axis && a==2 || y==6 && a+b<=1) return 'R';
            if (a==6 && b==6 && y<=8 || a==5 && b==5 && y>=8 && y<=10) return 'R';
            if (a==9 && b<=1 && y<=3) return 'R';
            if (b==1 && a==9 && y<=6 || y==6 && b==1 && a==8) return 'R';
            if (a==7 && b==1 && y>=6 && y<=8 || a==6 && b<=1 && y==8) return 'R';
            if (axis && a==6 && y==9) return 'R';
            if (y==11 && ring==8 && b>=2 && a-b>=1) return 'R';
            if (r<=4.5 || y>=4 && r<=9.5 && (axis || diagonal)) return 'A';
        }
        return ' ';
    }
}
