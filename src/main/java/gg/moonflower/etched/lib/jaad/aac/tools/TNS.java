package gg.moonflower.etched.lib.jaad.aac.tools;

import gg.moonflower.etched.lib.jaad.aac.AACException;
import gg.moonflower.etched.lib.jaad.aac.SampleFrequency;
import gg.moonflower.etched.lib.jaad.aac.syntax.BitStream;
import gg.moonflower.etched.lib.jaad.aac.syntax.Constants;
import gg.moonflower.etched.lib.jaad.aac.syntax.ICSInfo;
import gg.moonflower.etched.lib.jaad.aac.syntax.ICStream;

/**
 * Temporal Noise Shaping (ISO/IEC 14496-3, 4.6.9).
 * <p>
 * The original JAAD class only parsed the bitstream and left the filtering unimplemented, which caused audible
 * artifacts in every frame that uses TNS. The filtering is implemented here.
 *
 * @author in-somnia
 */
public class TNS implements Constants {

	private static final int TNS_MAX_ORDER = 20;
	private static final int[] SHORT_BITS = {1, 4, 3}, LONG_BITS = {2, 6, 5};
	//bitstream
	private final int[] nFilt;
	private final int[] coefRes;
	private final int[][] length, order;
	private final boolean[][] direction;
	private final float[][][] coef;
	// processing buffers
	private final float[] lpc;
	private final float[] tmp;
	private final float[] state;

	public TNS() {
		nFilt = new int[8];
		coefRes = new int[8];
		length = new int[8][4];
		direction = new boolean[8][4];
		order = new int[8][4];
		coef = new float[8][4][TNS_MAX_ORDER];
		lpc = new float[TNS_MAX_ORDER+1];
		tmp = new float[TNS_MAX_ORDER+1];
		state = new float[TNS_MAX_ORDER];
	}

	public void decode(BitStream in, ICSInfo info) throws AACException {
		final int windowCount = info.getWindowCount();
		final int[] bits = info.isEightShortFrame() ? SHORT_BITS : LONG_BITS;

		for(int w = 0; w<windowCount; w++) {
			if((nFilt[w] = in.readBits(bits[0]))!=0) {
				coefRes[w] = in.readBit()+3;

				for(int filt = 0; filt<nFilt[w]; filt++) {
					length[w][filt] = in.readBits(bits[1]);

					if((order[w][filt] = in.readBits(bits[2]))>TNS_MAX_ORDER) throw new AACException("TNS filter out of range: "+order[w][filt]);
					else if(order[w][filt]!=0) {
						direction[w][filt] = in.readBool();
						final int coefCompress = in.readBit();
						final int coefLen = coefRes[w]-coefCompress;

						// Inverse quantization of the reflection coefficients
						final double iqfac = ((1<<(coefRes[w]-1))-0.5)/(Math.PI/2.0);
						final double iqfacM = ((1<<(coefRes[w]-1))+0.5)/(Math.PI/2.0);
						for(int i = 0; i<order[w][filt]; i++) {
							int value = in.readBits(coefLen);
							// Sign extend
							if((value&(1<<(coefLen-1)))!=0) value -= 1<<coefLen;
							coef[w][filt][i] = (float) Math.sin(value/(value>=0 ? iqfac : iqfacM));
						}
					}
				}
			}
		}
	}

	public void process(ICStream ics, float[] spec, SampleFrequency sf, boolean decode) {
		final ICSInfo info = ics.getInfo();
		final boolean shortWindow = info.isEightShortFrame();
		final int windowCount = info.getWindowCount();
		final int windowLength = info.getSWBOffsetMax();
		final int[] swbOffsets = info.getSWBOffsets();
		final int swbCount = info.getSWBCount();
		final int maxSFB = info.getMaxSFB();
		final int maxTnsSfb = sf.getMaximalTNS_SFB(shortWindow);

		for(int w = 0; w<windowCount; w++) {
			int bottom = swbCount;

			for(int filt = 0; filt<nFilt[w]; filt++) {
				final int top = bottom;
				bottom = Math.max(top-length[w][filt], 0);
				final int tnsOrder = Math.min(order[w][filt], TNS_MAX_ORDER);
				if(tnsOrder==0) continue;

				computeLpc(coef[w][filt], tnsOrder);

				int start = Math.min(Math.min(bottom, maxTnsSfb), maxSFB);
				start = Math.min(swbOffsets[start], windowLength);
				int end = Math.min(Math.min(top, maxTnsSfb), maxSFB);
				end = Math.min(swbOffsets[end], windowLength);

				final int size = end-start;
				if(size<=0) continue;

				final int offset = w*windowLength;
				if(direction[w][filt]) arFilter(spec, offset+end-1, size, -1, tnsOrder);
				else arFilter(spec, offset+start, size, 1, tnsOrder);
			}
		}
	}

	/**
	 * Converts the reflection coefficients to LPC coefficients.
	 */
	private void computeLpc(float[] reflection, int order) {
		lpc[0] = 1;
		for(int m = 1; m<=order; m++) {
			final float k = reflection[m-1];
			for(int i = 1; i<m; i++) {
				tmp[i] = lpc[i]+k*lpc[m-i];
			}
			for(int i = 1; i<m; i++) {
				lpc[i] = tmp[i];
			}
			lpc[m] = k;
		}
	}

	/**
	 * All-pole (inverse) TNS filter applied to the spectrum in place.
	 */
	private void arFilter(float[] spec, int pos, int size, int inc, int order) {
		for(int i = 0; i<order; i++) {
			state[i] = 0;
		}

		for(int i = 0; i<size; i++, pos += inc) {
			float y = spec[pos];
			for(int j = 0; j<order; j++) {
				y -= state[j]*lpc[j+1];
			}
			for(int j = order-1; j>0; j--) {
				state[j] = state[j-1];
			}
			state[0] = y;
			spec[pos] = y;
		}
	}
}
