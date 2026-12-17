# Calibration and decision design

## Two-minute target

Budget approximately 60–80 seconds for shuffled highlights, 20–30 seconds for deliberate doubles and the remainder for a review. Use up to two alphabet passes and eight extra targets. The user's own speed takes priority. Show progress, skip or finish early, and preserve a previous profile on cancellation. Evaluate elapsed time on participants. A time limit cannot guarantee useful evidence.

Collect intended target plus initial, release and trajectory coordinates normalized by key pitch. Exclude distant mistakes from fitting and count rejections. Keep geometry consistent. Learn the pooled median displacement. Estimate key-specific residuals with n/(n+lambda) shrinkage toward the shared estimate. Two examples per key do not support separate covariance estimation. If there are too few usable labels or wildly scattered observations, abstain. Protect core hits, row edges, controls, unrelated keys and ambiguous ties.

Use shared spread initially. Minimizing squared distance to shifted centers is equal to ranking by isotropic Gaussian log likelihood with equal priors. Margin equals runner-up distance squared minus best distance squared. Require a plausible absolute distance too. This score is not a calibrated probability. Use an independent held-out set to tune strength, margin and shrinkage.

## Repeat decision

Compare consecutive distinct contacts of the same unmodified raw letter using up-to-down gap, displacement in key units, contact duration and overlap. Protect intentional doubles using a fraction of a lower quantile of intentional gaps. Do not convert a suppressed tap into the next time anchor. Skip suppression after spatial edits and for negative gaps. Conflicting evidence, missing calibration or overlapping timing means keep. A restored letter is strong evidence against intervention. Lack of Undo supplies no reliable label.

Future training requires participant-confirmed accidental contacts as well as intentional repeats. Split by participant and session, hold out a final test set, standardize features using training data only, compare regularized logistic regression to a timer and report false suppression. Do not ship invented model weights. A character prior must win separately on names and Romanized Hinglish. Keep the dictionary-free mode.

## Experimental motion

Accelerometer and gyroscope observe phone translation and rotation. A phone on a table can report zero movement while fingers shake. Vehicle vibration can cause false positives. Estimate rhythmic device movement only during explicit practice. Track actual timestamps, sample gaps, sensor availability, orientation and missing data. Compare touch-only vs touch plus motion on identical participants and sessions before using it to alter input. Never turn a spectral peak into a diagnosis or assume an individual's tremor frequency from a condition. [Sensor definitions](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion).
