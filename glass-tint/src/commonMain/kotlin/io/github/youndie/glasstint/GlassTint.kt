package io.github.youndie.glasstint

/**
 * The user's Liquid Glass preference: the slider in iOS Settings › Display & Brightness ›
 * Liquid Glass, from clear to tinted.
 *
 * [amount] runs from 0 (clear, the most transparent glass) to 1 (tinted, the most frosted), in the
 * steps of 0.05 UIKit itself rounds the stored value to. [isExplicit] is false while the user has
 * never moved the slider; [amount] is then UIKit's default, [DEFAULT_AMOUNT].
 */
public class GlassTint(
    public val amount: Float,
    public val isExplicit: Boolean,
) {
    override fun equals(other: Any?): Boolean =
        other is GlassTint && other.amount == amount && other.isExplicit == isExplicit

    override fun hashCode(): Int = 31 * amount.hashCode() + isExplicit.hashCode()

    override fun toString(): String = "GlassTint(amount=$amount, isExplicit=$isExplicit)"

    public companion object {
        /** What UIKit uses while the slider has never been moved. */
        public const val DEFAULT_AMOUNT: Float = 0.5f
    }
}
