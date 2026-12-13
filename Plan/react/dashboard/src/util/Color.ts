import type { ColorArray, HSL, HSLA, HSV, RGB, RGBA } from './colors.js';
import {
    calculateCssHexColor,
    hexToRgb,
    hslaStringToArray,
    hslToHsv,
    hslToString,
    hsvToRgb,
    hsvToString,
    hsxStringToArray,
    rgbaStringToArray,
    rgbaToString,
    rgbStringToArray,
    rgbToHexString,
    rgbToHsl,
    rgbToString,
} from './colors.js';

export const getColorConverter = (color: unknown): Color | undefined => {
    try {
        if (typeof color === 'string') {
            if (color.startsWith('var('))
                return new HexColor(calculateCssHexColor(color));
            if (color.startsWith('#')) return new HexColor(color);
            if (
                color.startsWith('rgb(') ||
                (color.startsWith('rgba(') && color.endsWith(')'))
            )
                return new RgbaColor(color);
            if (
                color.startsWith('hsl(') ||
                (color.startsWith('hsla(') && color.endsWith(')'))
            )
                return new HslaColor(color);
            if (color.startsWith('hsv(') && color.endsWith(')'))
                return new HsvColor(color);
        }
    } catch (e) {
        console.warn('failed to parse color', color, e);
    }
    return undefined;
};

export function getColorArrayConverter(color: string, type: 'hex'): Color;
export function getColorArrayConverter(
    color: ColorArray,
    type: Exclude<ColorFormat, 'hex'>,
): Color;
export function getColorArrayConverter(
    color: string | ColorArray,
    type: string,
): Color | undefined;
export function getColorArrayConverter(
    color: string | ColorArray,
    type: string,
): Color | undefined {
    switch (type) {
        case 'hex':
            if (typeof color !== 'string') {
                return new HexColor(new RgbaColor(color).toHex());
            } else {
                return new HexColor(color);
            }
        case 'rgb':
        case 'rgba':
            return new RgbaColor(color);
        case 'hsl':
        case 'hsla':
            return new HslaColor(color);
        case 'hsv':
            return typeof color === 'string'
                ? new HsvColor(color)
                : new HsvColor([color[0], color[1], color[2]]);
        default:
            return undefined;
    }
}

export const withReducedSaturationRgba = (
    rgba: RGBA,
    reduceSaturationPercentage?: number,
): string => {
    const saturationReduction = reduceSaturationPercentage || 0.7;

    const [h, s, l] = getColorArrayConverter(rgba, 'rgba').toHslArray();
    if (Number.isNaN(h)) console.log(rgba, [h, s, l]);

    return (
        'hsl(' +
        h * 360 +
        ',' +
        s * 100 * saturationReduction +
        '%,' +
        l * 95 +
        '%)'
    );
};
export const getContrastColor = (color: string): string | undefined => {
    const converter = getColorConverter(color);
    if (!converter) return undefined;
    const luminance = converter.toLuminance();
    return luminance < 0.5 ? '#ffffff' : '#000000';
};

type ColorFormat = 'hex' | 'rgb' | 'rgba' | 'hsl' | 'hsla' | 'hsv';

export class Color {
    toHex(): string {
        return rgbToHexString(this.toRgbArray());
    }

    toRgbString(): string {
        return rgbToString(this.toRgbArray());
    }

    toRgbArray(): RGB {
        const [r, g, b] = this.toRgbaArray();
        return [r, g, b];
    }

    toRgbaString(): string {
        return rgbaToString(this.toRgbaArray());
    }

    toRgbaArray(): RGBA {
        const [r, g, b] = this.toRgbArray();
        return [r, g, b, 1];
    }

    toHslString(): string {
        return hslToString(this.toHslArray());
    }

    toHslArray(): HSL {
        return rgbToHsl(this.toRgbArray());
    }

    toHsvString(): string {
        return hsvToString(this.toHsvArray());
    }

    toHsvArray(): HSV {
        return hslToHsv(this.toHslArray());
    }

    toHsvaArray(): HSLA {
        const rgba = this.toRgbaArray();
        return [...this.toHslArray(), rgba[3]];
    }

    reduceSaturation(reductionPercentage?: number): Color {
        const rgba = this.toRgbaArray();
        const hslArray = new HslaColor(
            withReducedSaturationRgba(rgba, reductionPercentage),
        ).toHslArray();
        return new HslaColor([...hslArray, rgba[3]]);
    }

    increaseHue(amount: number): Color {
        const rgba = this.toRgbaArray();
        const hsv = this.toHsvArray();
        hsv[0] = (hsv[0] + amount) % 1;
        const asHsv = getColorArrayConverter(hsv, 'hsv');
        const asRgba = asHsv.toRgbaArray();
        asRgba[3] = rgba[3];
        return getColorArrayConverter(asRgba, 'rgba');
    }

    toLuminance(): number {
        const [r, g, b] = this.toRgbArray();
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255;
    }
}

class HexColor extends Color {
    private hexString: string;

    constructor(hexString: string) {
        super();
        this.hexString = hexString;
    }

    toHex(): string {
        return this.hexString;
    }

    toRgbArray(): RGB {
        return hexToRgb(this.hexString);
    }
}

class RgbaColor extends Color {
    private rgba: RGBA;

    constructor(rgba: string | RGB | RGBA) {
        super();
        if (typeof rgba === 'string') {
            if (rgba.startsWith('rgba')) {
                this.rgba = rgbaStringToArray(rgba);
            } else {
                this.rgba = [...rgbStringToArray(rgba), 1];
            }
        } else {
            if (rgba.length === 4) {
                this.rgba = rgba;
            } else {
                this.rgba = [...rgba, 1];
            }
        }
    }

    toHex(): string {
        return rgbToHexString(this.toRgbArray());
    }

    toRgbArray(): RGB {
        const [r, g, b] = this.rgba;
        return [r, g, b];
    }

    toRgbaArray(): RGBA {
        return this.rgba;
    }
}

class HslaColor extends Color {
    private hsla: HSLA;

    constructor(hsla: string | HSL | HSLA) {
        super();
        if (typeof hsla === 'string') {
            if (hsla.startsWith('hsla')) {
                this.hsla = hslaStringToArray(hsla);
            } else {
                this.hsla = [...hsxStringToArray(hsla), 1];
            }
        } else {
            if (hsla.length === 4) {
                this.hsla = hsla;
            } else {
                this.hsla = [...hsla, 1];
            }
        }
    }

    toHex(): string {
        return rgbToHexString(this.toRgbArray());
    }

    toRgbArray(): RGB {
        return hsvToRgb(this.toHsvArray());
    }

    toRgbaArray(): RGBA {
        const [r, g, b] = this.toRgbArray();
        return [r, g, b, this.hsla[3]];
    }

    toHslArray(): HSL {
        const [h, s, l] = this.hsla;
        return [h, s, l];
    }

    toHsvArray(): HSV {
        return hslToHsv(this.toHslArray());
    }
}

class HsvColor extends Color {
    private hsv: HSV;

    constructor(hsv: string | HSV) {
        super();
        if (typeof hsv === 'string') {
            this.hsv = hsxStringToArray(hsv);
        } else {
            this.hsv = hsv;
        }
    }

    toHsvArray(): HSV {
        return this.hsv;
    }

    toRgbArray(): RGB {
        return hsvToRgb(this.hsv);
    }
}
