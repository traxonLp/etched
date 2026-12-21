/**
 * AAC decoder based on JAAD by in-somnia (https://jaadec.sourceforge.net), taken from the public domain
 * release com.gitlab.9lukas5:jaad:0.8.8 and relocated to avoid conflicts with other copies of the library.
 * <p>
 * Changes made for Etched:
 * <ul>
 *     <li>Implemented Temporal Noise Shaping, which the original left unimplemented.</li>
 *     <li>Fixed the random number generator used for Perceptual Noise Substitution, which collapsed to zero and
 *     produced invalid samples.</li>
 *     <li>Removed the global logging configuration done by the decoder.</li>
 * </ul>
 * The original code is in the public domain; the changes are distributed under the license of this project.
 */
package gg.moonflower.etched.lib.jaad;
