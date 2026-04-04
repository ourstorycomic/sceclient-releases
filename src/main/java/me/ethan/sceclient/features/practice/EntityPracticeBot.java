package me.ethan.sceclient.features.practice;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraft.client.Minecraft;

public class EntityPracticeBot extends EntityZombie {

    public EntityPracticeBot(World worldIn) {
        super(worldIn);
        this.stepHeight = 1.0F;
        
        this.setCustomNameTag("\u00a7cPvPBot");
        this.setAlwaysRenderNameTag(true);
        this.setHealth(1.0F);
        this.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.knockbackResistance).setBaseValue(1.0D);
    }
    
    private boolean stationary = false;
    
    public void setStationary(boolean stationary) {
        this.stationary = stationary;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (this.isEntityInvulnerable(source)) {
            return false;
        }

        // Play hit sound locally
        if (this.worldObj.isRemote) {
            Minecraft.getMinecraft().theWorld.playSoundEffect(this.posX, this.posY, this.posZ, "random.successful_hit", 1.0F, 1.0F);
        }

        // If stationary (clutch mode), don't die
        if (this.stationary) {
            return true;
        }

        // Otherwise (PvP / Block-In), die normally
        this.setHealth(0.0F);
        this.setDead();
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        if (this.getHealth() <= 0.0F) {
            this.setDead();
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && !this.isDead) {
            double dx = mc.thePlayer.posX - this.posX;
            double dz = mc.thePlayer.posZ - this.posZ;
            double distanceSq = dx * dx + dz * dz;

            // Face the player
            float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
            this.rotationYaw = targetYaw;
            this.rotationYawHead = targetYaw;
            this.renderYawOffset = targetYaw;

            // Move straight at player
            if (!this.stationary && distanceSq > 0.1D) {
                double speed = 0.35D; // fast sprint
                this.motionX = (dx / Math.sqrt(distanceSq)) * speed;
                this.motionZ = (dz / Math.sqrt(distanceSq)) * speed;
                this.motionY = -0.08D; // keep on floor
            } else if (this.stationary) {
                this.motionX = 0;
                this.motionY = 0;
                this.motionZ = 0;
                this.velocityChanged = true;
            }

            this.moveEntity(this.motionX, this.motionY, this.motionZ);
            
            // Animate legs and arms
            double d0 = this.posX - this.prevPosX;
            double d1 = this.posZ - this.prevPosZ;
            float f4 = net.minecraft.util.MathHelper.sqrt_double(d0 * d0 + d1 * d1) * 4.0F;
            if (f4 > 1.0F) f4 = 1.0F;
            this.limbSwingAmount += (f4 - this.limbSwingAmount) * 0.4F;
            this.limbSwing += this.limbSwingAmount;
            
            // Sync server positions to prevent rendering glitches
            this.serverPosX = (int)(this.posX * 32.0D);
            this.serverPosY = (int)(this.posY * 32.0D);
            this.serverPosZ = (int)(this.posZ * 32.0D);

            // Auto-jump if hitting a block
            if (this.isCollidedHorizontally && this.onGround) {
                this.motionY = 0.42D;
            }
        }
    }
}
