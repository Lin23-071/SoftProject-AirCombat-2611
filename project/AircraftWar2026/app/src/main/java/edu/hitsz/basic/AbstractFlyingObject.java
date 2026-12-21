package edu.hitsz.basic;

import edu.hitsz.basic.GameBounds;

import edu.hitsz.aircraft.AbstractAircraft;

/**
 * 可飞行对象的基类（Android 版：去掉 BufferedImage 依赖，宽高由图片管理器注入）。
 * locationX/locationY 为图片中心位置坐标。
 */
// 职责：所有飞行物的共同基类：维护中心坐标、速度、碰撞尺寸和有效标记。飞机、子弹、道具都复用这些规则。
public abstract class AbstractFlyingObject {

    protected int locationX;
    protected int locationY;
    protected int speedX;
    protected int speedY;

    // x/y 轴长度：由子类构造时按图片实际尺寸设置（-1 表示未设置）
    protected int width = -1;
    protected int height = -1;

    protected boolean isValid = true;

    // 无参构造保留字段默认值；需要位置和贴图尺寸的实际对象走下方带参构造。
    public AbstractFlyingObject() {}

    // 初始化中心坐标和速度，并准备飞行物尺寸；子类复用这些位置与碰撞数据。
    public AbstractFlyingObject(int locationX, int locationY, int speedX, int speedY) {
        this.locationX = locationX;
        this.locationY = locationY;
        this.speedX = speedX;
        this.speedY = speedY;
        int[] size = SpriteSize.get(getClass().getSimpleName());
        if (size != null) setSize(size[0], size[1]);
    }

    /** 根据速度移动；横向触边则反向。 */
    // 按速度更新中心位置，作为飞机、子弹、道具运动的基础实现。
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
    // 使用双方位置和尺寸判断碰撞，调用方据阵营决定后续伤害、计分或拾取。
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

    // 读取飞行物中心的逻辑横坐标。
    public int getLocationX() { return locationX; }
    // 读取飞行物中心的逻辑纵坐标。
    public int getLocationY() { return locationY; }
    // 设置中心坐标；英雄机边界限制由 GameCore.moveHeroTo 先完成。
    public void setLocation(double locationX, double locationY) {
        this.locationX = (int) locationX;
        this.locationY = (int) locationY;
    }
    // 读取纵向移动速度。
    public int getSpeedY() { return speedY; }

    /** 由子类构造时按图片尺寸注入，碰撞判定用。 */
    // 读取用于绘制定位与碰撞的逻辑宽度。
    public int getWidth() { return width; }
    // 读取用于绘制定位与碰撞的逻辑高度。
    public int getHeight() { return height; }
    // 设置飞行物尺寸，避免碰撞层依赖 Bitmap。
    protected void setSize(int w, int h) { this.width = w; this.height = h; }

    // 只标记失效，集合移除交给 GameCore 的清理阶段。
    public void vanish() { isValid = false; }
    // 读取失效状态，碰撞和清理前先据此过滤。
    public boolean notValid() { return !isValid; }
}
