/*
 * Copyright (C) 2010 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.keyboard;

import helium314.keyboard.latin.SureTaps;
import helium314.keyboard.latin.common.Constants;

/**
 * This class handles key detection.
 */
public class KeyDetector implements SureTaps.Keys {
    private final int mKeyHysteresisDistanceSquared;
    private final int mKeyHysteresisDistanceForSlidingModifierSquared;

    private Keyboard mKeyboard;
    private int mCorrectionX;
    private int mCorrectionY;
    private int mHitCorrectionY;
    private LetterPrior mLetterPrior;

    /** Card 77ea3c4c step 2: odds of the next letter for the current word, or null without a language model. */
    public interface LetterPrior {
        NextLetterOdds odds();
    }

    // Tuned with TapAccuracyTest on Michelle's tap sequences; see the card for the numbers.
    /** Half size of the fixed core, as a fraction of the key: a touch in there always stays on that key. */
    public static float sCore = 0.25f;
    /** Spread of touches around the key center, as a fraction of the key size. */
    public static float sSigma = 0.4f;
    /** Weight of the language model against geometry. */
    public static float sAlpha = 0.5f;
    /** Lowest probability a letter can get, so unknown words stay typeable. */
    public static float sFloor = 0.005f;

    public KeyDetector() {
        this(0.0f /* keyHysteresisDistance */, 0.0f /* keyHysteresisDistanceForSlidingModifier */);
    }

    /**
     * Key detection object constructor with key hysteresis distances.
     *
     * @param keyHysteresisDistance if the pointer movement distance is smaller than this, the
     * movement will not be handled as meaningful movement. The unit is pixel.
     * @param keyHysteresisDistanceForSlidingModifier the same parameter for sliding input that
     * starts from a modifier key such as shift and symbols key.
     */
    public KeyDetector(final float keyHysteresisDistance,
            final float keyHysteresisDistanceForSlidingModifier) {
        mKeyHysteresisDistanceSquared = (int)(keyHysteresisDistance * keyHysteresisDistance);
        mKeyHysteresisDistanceForSlidingModifierSquared = (int)(
                keyHysteresisDistanceForSlidingModifier * keyHysteresisDistanceForSlidingModifier);
    }

    public void setKeyboard(final Keyboard keyboard, final float correctionX,
            final float correctionY) {
        if (keyboard == null) {
            throw new NullPointerException();
        }
        mCorrectionX = (int)correctionX;
        mCorrectionY = (int)correctionY;
        mKeyboard = keyboard;
    }

    public int getKeyHysteresisDistanceSquared(final boolean isSlidingFromModifier) {
        return isSlidingFromModifier
                ? mKeyHysteresisDistanceForSlidingModifierSquared : mKeyHysteresisDistanceSquared;
    }

    public int getTouchX(final int x) {
        return x + mCorrectionX;
    }

    // TODO: Remove vertical correction.
    public int getTouchY(final int y) {
        return y + mCorrectionY;
    }

    /**
     * LiBoard (card 77ea3c4c): thumbs land below the key center (Henze et al., CHI 2012), so key selection
     * looks a bit higher than the touch. Only the selection – coordinates for suggestions stay as touched,
     * the native sweet spots already model that offset.
     */
    public void setHitCorrectionY(final int hitCorrectionY) {
        mHitCorrectionY = hitCorrectionY;
    }

    public int getHitCorrectionY() {
        return mHitCorrectionY;
    }

    public void setLetterPrior(final LetterPrior letterPrior) {
        mLetterPrior = letterPrior;
    }

    public Keyboard getKeyboard() {
        return mKeyboard;
    }

    public boolean alwaysAllowsKeySelectionByDraggingFinger() {
        return false;
    }

    /**
     * Detect the key whose hitbox the touch point is in.
     *
     * @param x The x-coordinate of a touch point
     * @param y The y-coordinate of a touch point
     * @return the key that the touch point hits.
     */
    public Key detectHitKey(final int x, final int y) {
        if (mKeyboard == null) {
            return null;
        }
        final int touchX = getTouchX(x);
        // LiBoard (Befund dbf9274c): everything above the top row belongs to the top row – a tap at its
        // upper edge (shifted up by the hit correction) or forwarded from the lower band of the strip
        final int rawY = Math.max(getTouchY(y), mKeyboard.mTopPadding);
        final int correctedY = Math.max(getTouchY(y) + mHitCorrectionY, mKeyboard.mTopPadding);
        final Key rawKey = spaceOwningGap(touchX, rawY, findKey(touchX, rawY));
        // The hit correction only moves between letters (Michelle 16.10.): a tap visibly on space, Shift, Delete,
        // "123", emoji or Enter stays that key, and a tap on a letter never becomes one of them.
        final Key correctedKey = correctedY == rawY ? rawKey : findKey(touchX, correctedY);
        final boolean useCorrection = correctedKey == rawKey
                || (isLetter(correctedKey) && (rawKey == null || isLetter(rawKey)));
        final Key primaryKey = useCorrection ? correctedKey : rawKey;
        final int touchY = useCorrection ? correctedY : rawY;
        if (mLetterPrior != null && isLetter(primaryKey)) {
            return preferProbableLetter(primaryKey, touchX, touchY);
        }
        return primaryKey;
    }

    /**
     * The gap between two rows belongs to the hitbox of the key above. Its lower half goes to the space bar below if the
     * word is more likely to end here than to go on with the letter above (Michelle 16.10.: 3 px above the visible top
     * of space became "v", a lost space glues two words). Without language model nothing changes: half the gap for
     * space turned "n" into a space more often than it saved one (TapAccuracyTest).
     */
    private Key spaceOwningGap(final int touchX, final int touchY, final Key key) {
        if (key == null || mLetterPrior == null || !isLetter(key) || touchY < key.getY() + key.getHeight()) {
            return key; // visibly on the key
        }
        final int gapBottom = key.getHitBox().bottom;
        if (2 * touchY < key.getY() + key.getHeight() + gapBottom) {
            return key; // upper half of the gap
        }
        final Key below = findKey(touchX, gapBottom);
        if (below == null || below.getCode() != Constants.CODE_SPACE) {
            return key;
        }
        final NextLetterOdds odds = mLetterPrior.odds();
        return odds != null && odds.ofWordEnd() > odds.of(key.getCode()) ? below : key;
    }

    private Key findKey(final int touchX, final int touchY) {
        int minDistance = Integer.MAX_VALUE;
        Key primaryKey = null;
        for (final Key key: mKeyboard.getNearestKeys(touchX, touchY)) {
            // An edge key always has its enlarged hitbox to respond to an event that occurred in
            // the empty area around the key. (@see Key#markAsLeftEdge(KeyboardParams)} etc.)
            if (!key.isOnKey(touchX, touchY)) {
                continue;
            }
            final int distance = key.squaredDistanceToEdge(touchX, touchY);
            if (distance > minDistance) {
                continue;
            }
            // To take care of hitbox overlaps, we compare key's code here too.
            if (primaryKey == null || distance < minDistance
                    || key.getCode() > primaryKey.getCode()) {
                minDistance = distance;
                primaryKey = key;
            }
        }
        return primaryKey;
    }

    /**
     * Card 77ea3c4c step 3: was this letter tapped surely, i.e. inside the core of its key (after the hit
     * correction)? [x], [y] are touch coordinates as stored in the word composer. The case of [code] may
     * differ from the current keyboard, so both cases are looked up.
     */
    public boolean isSureTap(final int code, final int x, final int y) {
        if (mKeyboard == null || !Constants.isValidCoordinate(x) || !Constants.isValidCoordinate(y)) {
            return false;
        }
        final Key key = findEitherCase(code);
        if (key == null) {
            return false;
        }
        final int touchY = Math.max(y + mHitCorrectionY, mKeyboard.mTopPadding);
        final float dx = (x - (key.getX() + key.getWidth() / 2f)) / key.getWidth();
        final float dy = (touchY - (key.getY() + key.getHeight() / 2f)) / key.getHeight();
        return Math.abs(dx) <= sCore && Math.abs(dy) <= sCore;
    }

    /** Card 77ea3c4c step 3: keys [a] and [b] touch each other on the current keyboard (gap under half a key). */
    @Override
    public boolean areNeighbours(final int a, final int b) {
        if (mKeyboard == null) {
            return false;
        }
        final Key ka = findEitherCase(a);
        final Key kb = findEitherCase(b);
        if (ka == null || kb == null || ka == kb) {
            return false;
        }
        final int unit = mKeyboard.mMostCommonKeyWidth / 2;
        final int gapX = Math.max(0, Math.max(ka.getX(), kb.getX()) - Math.min(ka.getX() + ka.getWidth(), kb.getX() + kb.getWidth()));
        final int gapY = Math.max(0, Math.max(ka.getY(), kb.getY()) - Math.min(ka.getY() + ka.getHeight(), kb.getY() + kb.getHeight()));
        return gapX < unit && gapY < unit;
    }

    @Override
    public boolean hasKey(final int code) {
        return mKeyboard != null && findEitherCase(code) != null;
    }

    private Key findEitherCase(final int code) {
        Key key = mKeyboard.getKey(code);
        if (key == null) key = mKeyboard.getKey(Character.toLowerCase(code));
        if (key == null) key = mKeyboard.getKey(Character.toUpperCase(code));
        return key;
    }

    private static boolean isLetter(final Key key) {
        return key != null && key.getCode() > 0 && Character.isLetter(key.getCode());
    }

    /**
     * Invisible hit zones like Apple's (US 8,232,973; Gunawardana et al., IUI 2010): outside the fixed core of the
     * touched key, a neighbouring letter wins if it is much more likely to come next. Visible keys never change.
     * Only letters take part, so Enter, Delete, Shift, "123" and space are never hit through an enlarged zone.
     * A neighbour's zone reaches at most into the touched key's half facing it, and never into the core.
     */
    private Key preferProbableLetter(final Key primary, final int x, final int y) {
        final float w = primary.getWidth();
        final float h = primary.getHeight();
        final float cx = primary.getX() + w / 2f;
        final float cy = primary.getY() + h / 2f;
        final float dx = (x - cx) / w;
        final float dy = (y - cy) / h;
        if (Math.abs(dx) <= sCore && Math.abs(dy) <= sCore) {
            return primary;
        }
        final NextLetterOdds odds = mLetterPrior.odds();
        if (odds == null) {
            return primary;
        }
        final float twoSigmaSquared = 2 * sSigma * sSigma;
        Key best = primary;
        float bestScore = -(dx * dx + dy * dy) / twoSigmaSquared + sAlpha * odds.logOf(primary.getCode(), sFloor);
        for (final Key key : mKeyboard.getNearestKeys(x, y)) {
            if (key == primary || !isLetter(key)) {
                continue;
            }
            final float nx = (key.getX() + key.getWidth() / 2f - cx) / w;
            final float ny = (key.getY() + key.getHeight() / 2f - cy) / h;
            // direct neighbours only, and the touch must lie in the touched key's half facing that neighbour
            if (Math.abs(nx) > 1.6f || Math.abs(ny) > 1.6f || dx * nx + dy * ny <= 0) {
                continue;
            }
            final float ex = dx - nx;
            final float ey = dy - ny;
            final float score = -(ex * ex + ey * ey) / twoSigmaSquared + sAlpha * odds.logOf(key.getCode(), sFloor);
            if (score > bestScore) {
                bestScore = score;
                best = key;
            }
        }
        return best;
    }
}
