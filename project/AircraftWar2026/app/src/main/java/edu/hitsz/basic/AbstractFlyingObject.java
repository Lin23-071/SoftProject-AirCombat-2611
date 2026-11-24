package edu.hitsz.basic;

import edu.hitsz.basic.GameBounds;

import edu.hitsz.aircraft.AbstractAircraft;

/**
 * 可飞行对象的基类（Android 版：去掉 BufferedImage 依赖，宽高由图片管理器注入）。
 * locationX/locationY 为图片中心位置坐标。
 */
public abstract class AbstractFlyingObject {

    protected int locationX;
    protected int locationY;
    protected int speedX;
    protected int speedY;

    // x/y 轴长度：由子类构造时按图片实际尺寸设置（-1 表示未设置）
    protected int width = -1;
    protected int height = -1;

    protected boolean isValid = true;

    public AbstractFlyingObject() {}

    public AbstractFlyingObject(int locationX, int locationY, int speedX, int speedY) {
        this.locationX = locationX;
        this.locationY = locationY;
        this.speedX = speedX;
        this.speedY = speedY;
        int[] size = SpriteSize.get(getClass().getSimpleName());
        if (size != null) setSize(size[0], size[1]);
    }

    /** 根据速度移动；横向触边则反向。 */
    public void forward() {
        locationX += speedX;
        locationY += speedY;
        if (locationX <= 0 || locationX >= GameBounds.WIDTH) {
            speedX = -speedX;
        }
    }

    /**
     * 碰撞检测：对方坐标进入我方范围即击中（矩形重叠）。
     * 飞机对象的 y 方向判定区域是其他对象的一半（factor=2）。
     */
    public boolean crash(AbstractFlyingObject flyingObject) {
        int factor = this instanceof AbstractAircraft ? 2 : 1;
        int fFactor = flyingObject instanceof AbstractAircraft ? 2 : 1;
        int x = flyingObject.getLocationX();
        int y = flyingObject.getLocationY();
        int fWidth = flyingObject.getWidth();
        int fHeight = flyingObject.getHeight();
        return x + (fWidth + this.getWidth()) / 2 > locationX
                && x - (fWidth + this.getWidth()) / 2 < locationX
                && y + (fHeight / fFactor + this.getHeight() / factor) / 2 > locationY
                && y - (fHeight / fFactor + this.getHeight() / factor) / 2 < locationY;
    }

    public int getLocationX() { return locationX; }
    public int getLocationY() { return locationY; }
    public void setLocation(double locationX, double locationY) {
        this.locationX = (int) locationX;
        this.locationY = (int) locationY;
    }
    public int getSpeedY() { return speedY; }

    /** 由子类构造时按图片尺寸注入，碰撞判定用。 */
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    protected void setSize(int w, int h) { this.width = w; this.height = h; }

    public void vanish() { isValid = false; }
    public boolean notValid() { return !isValid; }
}
