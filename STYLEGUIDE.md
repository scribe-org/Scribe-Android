# Style Guide

Thank you for following our style guide! The team asks that you familiarize yourself with this guide and follow it for any contributions. Doing so makes PRs and general code collaboration much more effective :)

We'll also link to this document in cases where this guide has not been followed. If that's what brought you here, no stress! Thanks for your interest and your drive to contribute to open-source and Scribe in particular! 🩵💙

If you have questions or would like to communicate with the team, please [join us in our public Matrix chat rooms](https://matrix.to/#/#scribe_community:matrix.org). We'd be happy to hear from you!

## Contents

- [Colors](#colors)
- [Text styles](#text-styles)
    - [Font](#font)
    - [Text size](#text-size)
- [Shapes](#shapes)
- [Localization](#localization)
- [Spacing](#spacing)
- [Comments](#comments)

## Colors

<sub><a href="#top">Back to top.</a></sub>

## Text styles

### Font

<sub><a href="#top">Back to top.</a></sub>

### Text size

<sub><a href="#top">Back to top.</a></sub>

## Shapes

Use these named values for corners, borders and shadows instead of writing new numbers. In Compose they are in `ui/theme/Shapes.kt`, and the same values are `shape_*` dimens in `values/dimens.xml` for XML. The screens do not use them yet.

| Token                | Compose                            | XML dimen                          | Value           |
| -------------------- | ---------------------------------- | ---------------------------------- | --------------- |
| Extra small corner   | `ScribeShapes.extraSmall`          | `shape_corner_extra_small`         | 4dp             |
| Small corner         | `ScribeShapes.small`               | `shape_corner_small`               | 8dp             |
| Medium corner        | `ScribeShapes.medium`              | `shape_corner_medium`              | 12dp            |
| Large corner         | `ScribeShapes.large`               | `shape_corner_large`               | 14dp            |
| Extra large corner   | `ScribeShapes.extraLarge`          | `shape_corner_extra_large`         | 24dp            |
| Pill (fully rounded) | `ScribePillShape`                  | Compose only                       | 50%             |
| Border               | `ScribeBorderWidth.Default`        | `shape_border_width`               | 1dp             |
| Strong border        | `ScribeBorderWidth.Strong`         | `shape_border_width_strong`        | 2dp             |
| Elevation            | `ScribeElevation.None` to `.Large` | `shape_elevation_none` to `_large` | 0, 1, 2, 4, 8dp |

`rounded_corner_radius_standard` (14dp) and `rounded_corner_radius_small` stay as names for the large and extra small corners. `rounded_corner_radius_small` is 4dp by default, but 3dp in landscape and 6dp on w1240dp screens. `rounded_corner_radius_big` (10dp) is deprecated and has no uses. `command_button_corner_radius` and `bottom_sheet_corner_radius` keep their own values for each screen size.

<sub><a href="#top">Back to top.</a></sub>

## Localization

<sub><a href="#top">Back to top.</a></sub>

## Spacing

<sub><a href="#top">Back to top.</a></sub>

## Comments

<sub><a href="#top">Back to top.</a></sub>
