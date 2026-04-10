import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.*;

/**
 * BunnyPet.java -- Tamagotchi-style bunny pet (Java Swing)
 *
 * OOP Concepts Used:
 * Encapsulation:
 *   Hunger and mood are maintained as internal variables and modified through game logic.
 *
 * Inheritance:
 *   BunnyPet extends JPanel to use GUI rendering features.
 *
 * Polymorphism:
 *   paintComponent() and actionPerformed() override parent methods to provide custom behavior.
 *
 * Abstraction:
 *   ActionListener interface is used to handle button events without exposing implementation details.
 */

public class BunnyPet extends JPanel implements ActionListener {

    BufferedImage sheet;
    final int TILE = 32, SCALE = 4;

    final int[] FRAMES = {
        8,6,6,6,6,6,6,6,6,6,
        2,2,2,2,2,2,
        9,9,9,9,9,9,9,9,
        6,4,8,5,6,8,5,6,11,11
    };

    static final int WALK_RIGHT   = 4,  WALK_LEFT    = 5;
    static final int SLEEP_SIDE_L = 10, SLEEP_SIDE_R = 11;
    static final int SLEEP_TUM_L  = 12, SLEEP_TUM_R  = 13;
    static final int SLEEP_TIRE_L = 14, SLEEP_TIRE_R = 15;
    static final int EAT_LEFT     = 18, EAT_RIGHT    = 19;
    static final int LOOK_AROUND  = 24, BREATHE      = 25;
    static final int WIGGLE_BOTH  = 28, SCRATCH_R    = 32;

    static final int[] SLEEP_ROWS = {
        SLEEP_SIDE_L, SLEEP_SIDE_R, SLEEP_TUM_L, SLEEP_TUM_R, SLEEP_TIRE_L, SLEEP_TIRE_R
    };

    // ── States ────────────────────────────────────────────────────────────────
    // PLAYING = bunny is chasing / interacting with the ball
    enum State { IDLE, WALKING, EATING, GOING_TO_BED, SLEEPING, HAPPY, PLAYING }
    State state = State.IDLE;

    int    row = BREATHE, frame = 0;
    int    animTick = 0, stateTick = 0;
    double bunnyX = 240, bunnyY = 300, targetX = 240;
    int    groundY = 300;

    // Jump
    double  jumpVelY = 0;
    boolean jumping  = false;

    // Ball
    double  ballX = -200, ballY = 0, ballVX = 0, ballVY = 0;
    boolean ballActive  = false;
    int     ballLifeTick = 0;          // counts up while ball exists
    static final int BALL_LIFETIME = 220;  // ticks before ball fades out
    // How many times the bunny has already chased the ball this session
    int     chasesLeft = 0;
    double  lastKickDir = 1;   // alternates each kick
    boolean chasingBall = false;       // true while walking toward the ball

    int sleepRow = SLEEP_SIDE_L;

    private int hunger = 70, mood = 70;
    int foodCount = 3;

    final int BOWL_X = 140, BED_X = 490;

    int[]   fireflyX = new int[8], fireflyY = new int[8];
    float[] cloudX = {50, 200, 350, 150, 300};
    float[] cloudY = {40,  70,  25,  90,  55};

    JButton feedBtn, playBtn;

    public BunnyPet() {
        setPreferredSize(new Dimension(600, 450));
        setLayout(null);

        feedBtn = makeBtn("FEED", new Color(255,200,150), 480, 10);
        playBtn = makeBtn("PLAY", new Color(200,220,255), 480, 55);
        add(feedBtn); add(playBtn);

        try { sheet = ImageIO.read(new File("bunny.png")); }
        catch (Exception e) { System.err.println("bunny.png not found!"); }

        for (int i = 0; i < fireflyX.length; i++) {
            fireflyX[i] = (int)(Math.random() * 600);
            fireflyY[i] = (int)(Math.random() * 200 + 200);
        }

        new Timer(70, e -> { update(); repaint(); }).start();

        new Timer(5000, e -> {
            if (state != State.EATING) {
                hunger = Math.max(0, hunger - 3);
                mood   = Math.max(0, mood   - 1);
            }
        }).start();

        addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                int hw = TILE * SCALE / 2;
                Rectangle hitbox = new Rectangle(
                    (int)bunnyX - hw, (int)bunnyY - TILE*SCALE, TILE*SCALE, TILE*SCALE);
                if (hitbox.contains(e.getPoint()) &&
                    (state == State.IDLE || state == State.WALKING)) {
                    mood = Math.min(100, mood + 15);
                    jumpVelY = -12; jumping = true;
                    setState(State.HAPPY);
                }
            }
        });
    }

    JButton makeBtn(String label, Color bg, int x, int y) {
        JButton b = new JButton(label);
        b.setFont(new Font("Segoe UI", Font.BOLD, 12));
        b.setBackground(bg); b.setForeground(new Color(80,50,30));
        b.setBounds(x, y, 100, 35);
        b.addActionListener(this);
        return b;
    }

    // ── Update ────────────────────────────────────────────────────────────────
    void update() {
        animTick++; stateTick++;

        int speed = (row == BREATHE || (row >= SLEEP_SIDE_L && row <= SLEEP_TIRE_R)) ? 12 : 6;
        if (animTick % speed == 0) frame = (frame + 1) % FRAMES[row];

        for (int i = 0; i < cloudX.length; i++) { cloudX[i] += 0.2f; if (cloudX[i] > 650) cloudX[i] = -100; }
        for (int i = 0; i < fireflyX.length; i++) {
            fireflyX[i] += (int)(Math.random()*3-1); fireflyY[i] += (int)(Math.random()*3-1);
            fireflyX[i] = Math.max(0, Math.min(600, fireflyX[i]));
            fireflyY[i] = Math.max(180, Math.min(350, fireflyY[i]));
        }

        // Jump physics
        if (jumping) {
            bunnyY += jumpVelY; jumpVelY += 1.5;
            if (bunnyY >= groundY) { bunnyY = groundY; jumping = false; jumpVelY = 0; }
        }

        // Ball physics + lifetime
        if (ballActive) {
            ballLifeTick++;

            ballX += ballVX; ballY += ballVY;
            ballVY += 1.2;
            if (ballY >= groundY - 8) {
                ballY = groundY - 8;
                ballVY = -ballVY * 0.55;
                ballVX *= 0.88;
                if (Math.abs(ballVY) < 2) ballVY = 0;
            }
            if (ballX < 8)  { ballX =  8; ballVX = Math.abs(ballVX); }
            if (ballX > 572){ ballX = 572; ballVX = -Math.abs(ballVX); }

            // Ball settles or lifetime runs out
            boolean settled = Math.abs(ballVX) < 0.3 && ballVY == 0;
            if (settled || ballLifeTick >= BALL_LIFETIME) {
                ballActive = false;
                chasingBall = false;
                if (state == State.PLAYING) setState(State.IDLE);
            }

            // Bunny-ball collision: if bunny is close, kick it back the other way
            double dist = Math.abs(bunnyX - ballX);
            if (dist < 30 && Math.abs(bunnyY - ballY) < 40 && chasesLeft > 0) {
                // Reverse direction so bunny has to run the other way
                lastKickDir = -lastKickDir;
                ballVX = lastKickDir * (6 + Math.random() * 4);
                ballVY = -(6 + Math.random() * 3);
                jumpVelY = -7; jumping = true;
                mood = Math.min(100, mood + 5);
                chasesLeft--;
            }
        }

        switch (state) {

            case IDLE:
                if      (stateTick < 180) setRow(BREATHE);
                else if (stateTick < 210) setRow(LOOK_AROUND);
                else {
                    stateTick = 0;
                    if (hunger < 30 && foodCount > 0) walkTo(BOWL_X, State.EATING);
                    else                              walkTo(BED_X,  State.GOING_TO_BED);
                }
                break;

            case WALKING:
                double dx = targetX - bunnyX;
                if (Math.abs(dx) > 3) {
                    bunnyX += Math.signum(dx) * 2.0;
                    setRow(dx > 0 ? WALK_RIGHT : WALK_LEFT);
                } else setState(State.IDLE);
                break;

            case EATING:
                double ex = targetX - bunnyX;
                if (Math.abs(ex) > 3) {
                    bunnyX += Math.signum(ex) * 2.5;
                    setRow(ex > 0 ? WALK_RIGHT : WALK_LEFT);
                } else {
                    setRow(EAT_LEFT);
                    if (stateTick > 100) {
                        hunger = Math.min(100, hunger + 40);
                        mood   = Math.min(100, mood   + 10);
                        foodCount--;
                        walkTo(BED_X, State.GOING_TO_BED);
                    }
                }
                break;

            case GOING_TO_BED:
                double bx = BED_X - bunnyX;
                if (Math.abs(bx) > 3) {
                    bunnyX += Math.signum(bx) * 2.0;
                    setRow(bx > 0 ? WALK_RIGHT : WALK_LEFT);
                } else {
                    sleepRow = SLEEP_ROWS[(int)(Math.random() * SLEEP_ROWS.length)];
                    setState(State.SLEEPING);
                }
                break;

            case SLEEPING:
                setRow(sleepRow);
                if (stateTick > 250) setState(State.IDLE);
                break;

            case HAPPY:
                setRow(stateTick < 60 ? WIGGLE_BOTH : SCRATCH_R);
                if (stateTick > 120) { jumping = false; setState(State.IDLE); }
                break;

            case PLAYING:
                if (!ballActive) { setState(State.IDLE); break; }

                double pdx = ballX - bunnyX;

                if (Math.abs(pdx) > 10) {
                    bunnyX += Math.signum(pdx) * 3.5;
                    setRow(pdx > 0 ? WALK_RIGHT : WALK_LEFT);
                } else {
                    setRow(WIGGLE_BOTH);
                }
                break;
        }
    }

    void walkTo(double tx, State next) {
        targetX = tx;
        setRow(tx > bunnyX ? WALK_RIGHT : WALK_LEFT);
        state = next; stateTick = 0;
    }

    void setState(State s) { state = s; stateTick = 0; frame = 0; }
    void setRow(int r)     { if (row != r) { row = r; frame = 0; } }

    // ── Buttons ───────────────────────────────────────────────────────────────
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == feedBtn) {
            if (foodCount > 0 && state != State.EATING && state != State.GOING_TO_BED)
                walkTo(BOWL_X, State.EATING);
        } else {
            if (state == State.IDLE || state == State.WALKING || state == State.HAPPY) {
                mood = Math.min(100, mood + 20);
                // Spawn ball near bunny, flung to the right
                // Kick ball opposite to bunny direction so it has to chase
                lastKickDir  = (bunnyX < 300) ? 1 : -1;
                ballX = bunnyX + lastKickDir * 20;
                ballY = groundY - 8;
                ballVX = lastKickDir * (6 + Math.random() * 3);
                ballVY = -(6 + Math.random() * 3);
                ballActive   = true;
                ballLifeTick = 0;
                chasesLeft   = 3;
                chasingBall  = true;
                // Bunny jumps as it kicks
                jumpVelY = -10; jumping = true;
                setState(State.PLAYING);
            }
        }
    }

    // ── Paint ─────────────────────────────────────────────────────────────────
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int W = getWidth(), H = getHeight();
        groundY = H - 130;
        if (bunnyY == 300) bunnyY = groundY;

        // Background
        g.setPaint(new GradientPaint(0,0,new Color(20,30,60), 0,groundY,new Color(60,40,80)));
        g.fillRect(0, 0, W, groundY);

        g.setColor(new Color(255,255,200,180));
        for (int i = 0; i < 60; i++) g.fillOval((i*131)%W, (i*253)%(groundY-50), 2, 2);

        g.setColor(new Color(255,245,200)); g.fillOval(W-80,30,45,45);
        g.setColor(new Color(20,30,60));   g.fillOval(W-70,25,40,40);

        for (int i = 0; i < cloudX.length; i++) {
            g.setColor(new Color(80,70,100,150));
            g.fillRoundRect((int)cloudX[i],(int)cloudY[i],70,25,15,15);
            g.fillRoundRect((int)cloudX[i]+15,(int)cloudY[i]-8,50,25,15,15);
        }

        for (int i = 0; i < fireflyX.length; i++) {
            int a = (int)(Math.sin(System.currentTimeMillis()/200.0+i)*50+150);
            g.setColor(new Color(255,255,150,a));  g.fillOval(fireflyX[i],fireflyY[i],5,5);
            g.setColor(new Color(255,200,50,a/2)); g.fillOval(fireflyX[i]-2,fireflyY[i]-2,9,9);
        }

        g.setColor(new Color(40,55,45));
        g.fillOval(-100,groundY-70,300,120); g.fillOval(150,groundY-60,250,110); g.fillOval(380,groundY-75,280,120);

        g.setPaint(new GradientPaint(0,groundY,new Color(50,80,45),0,H,new Color(30,50,35)));
        g.fillRect(0, groundY, W, H-groundY);

        g.setColor(new Color(70,110,60,100));
        for (int i = 0; i < 30; i++) g.fillRect((i*47)%W, groundY-3, 2, 6);

        // Bowl
        int bowlCX = 90, bowlY = groundY - 18;
        g.setColor(new Color(100,70,50));   g.fillOval(bowlCX-25,bowlY+15,50,12);
        g.setColor(new Color(180,140,100)); g.fillRoundRect(bowlCX-22,bowlY-5,44,20,8,8);
        g.fillOval(bowlCX-22,bowlY-8,44,12);
        if (foodCount > 0) {
            g.setColor(new Color(210,150,70));
            g.fillOval(bowlCX-12,bowlY-10,8,8); g.fillOval(bowlCX-2,bowlY-13,8,8); g.fillOval(bowlCX+8,bowlY-9,8,8);
        }
        g.setColor(new Color(255,220,180)); g.setFont(new Font("Segoe UI",Font.BOLD,10));
        g.drawString("x" + foodCount, bowlCX-8, bowlY+28);

        // Bed (drawn before bunny)
        int bedY = groundY - 10;
        g.setColor(new Color(120,80,100));  g.fillRoundRect(BED_X-40,bedY,80,18,10,10);
        g.setColor(new Color(200,150,180)); g.fillOval(BED_X-30,bedY-8,52,14);

        // Ball — fades out near end of lifetime
        if (ballActive) {
            float lifeRatio = 1f - (float)ballLifeTick / BALL_LIFETIME;
            int alpha = (int)(255 * Math.min(1f, lifeRatio * 3));  // fades in last third
            g.setColor(new Color(255, 80, 80, alpha));
            g.fillOval((int)ballX - 8, (int)ballY - 8, 16, 16);
            g.setColor(new Color(255, 180, 180, alpha));
            g.fillOval((int)ballX - 4, (int)ballY - 6, 6, 5);
        }

        // Shadow
        double shadowScale = jumping ? Math.max(0.3, 1.0 - (groundY - bunnyY) / 120.0) : 1.0;
        int sw = (int)(60 * shadowScale), sh = (int)(15 * shadowScale);
        g.setColor(new Color(0,0,0,60));
        g.fillOval((int)bunnyX - sw/2, groundY + 5, sw, sh);

        // Bunny sprite
        if (sheet != null) {
            int fi = frame % FRAMES[row];
            BufferedImage spr = sheet.getSubimage(fi * TILE, row * TILE, TILE, TILE);
            g.drawImage(spr,
                (int)bunnyX - TILE*SCALE/2,
                (int)bunnyY - TILE*SCALE + 15,
                TILE*SCALE, TILE*SCALE, null);
        }

        // HUD
        g.setColor(new Color(30,25,35,220)); g.fillRoundRect(10,10,200,100,15,15);
        g.setColor(new Color(180,150,130));  g.drawRoundRect(10,10,200,100,15,15);

        g.setColor(new Color(255,220,180)); g.setFont(new Font("Segoe UI",Font.BOLD,14));
        g.drawString("Bunny", 20, 32);

        g.setFont(new Font("Segoe UI",Font.BOLD,10));
        drawBar(g, "HUNGER", hunger, new Color(255,140,60),  42);
        drawBar(g, "MOOD",   mood,   new Color(255,100,140), 62);

        String kaomoji = switch(state) {
            case IDLE        -> mood > 60 ? "(=^.^=)" : "(=;.;=)";
            case WALKING     -> "( =^-^)=>";
            case EATING      -> "(=^-^=) ~nom";
            case GOING_TO_BED-> "(-.-)  zzZ";
            case SLEEPING    -> "(=zzZ=)";
            case HAPPY       -> "(=^w^=)!!!";
            case PLAYING     -> "(*^-^*) ~ball";
        };
        g.setColor(new Color(255,220,180));
        g.setFont(new Font("Segoe UI", Font.BOLD, 11));
        g.drawString(kaomoji, 20, 92);
    }

    void drawBar(Graphics2D g, String label, int val, Color col, int y) {
        g.setColor(new Color(200,180,160)); g.drawString(label, 20, y+10);
        g.setColor(new Color(100,80,70));   g.fillRoundRect(75, y, 120, 10, 5, 5);
        g.setColor(col);                    g.fillRoundRect(75, y, val*120/100, 10, 5, 5);
    }

    public static void main(String[] args) {
        JFrame f = new JFrame("Bunny Tamagotchi");
        f.add(new BunnyPet());
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.pack(); f.setLocationRelativeTo(null); f.setResizable(false); f.setVisible(true);
    }
}