package io.github.youndie.glasstint

/**
 * The user's Liquid Glass preference, from clear to tinted.
 *
 * On iOS 27 it is the slider in Settings › Display & Brightness › Liquid Glass: [amount] runs from 0
 * (clear, the most transparent glass) to 1 (tinted, the most frosted), in the steps of 0.05 UIKit
 * itself rounds the stored value to. [isExplicit] is false while the user has never moved the slider;
 * [amount] is then UIKit's default, [DEFAULT_AMOUNT].
 *
 * On iOS 26.1 to 26.x it is the Clear / Tinted switch, and [amount] is one of the scale's two ends:
 * 0 for Clear, 1 for Tinted. [isExplicit] is false while the switch has never been touched; [amount]
 * is then 0, iOS 26's default, Clear.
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
        /** What UIKit uses on iOS 27 while the slider has never been moved. */
        public const val DEFAULT_AMOUNT: Float = 0.5f
    }
}
