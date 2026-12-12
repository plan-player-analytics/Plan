import {
    createContext,
    PropsWithChildren,
    useCallback,
    useContext,
    useMemo,
    useState,
} from 'react';
import { hsvToHex, randomHSVColor } from '../../util/colors.js';

type ColorEditContextValue = {
    alreadyExists: boolean;
    name: string | undefined;
    color: string | undefined;
    deleting: boolean;
    setDeleting: (deleting: boolean) => void;
    onNameChange: (value: string) => void;
    onColorChange: (value: string) => void;
    open: boolean;
    editColor: (name: string, color: string) => void;
    finishEdit: () => void;
    discardEdit: () => void;
    editNewColor: () => void;
    deleteColor: (name: string) => void;
};

type ColorEditContextProviderProps = PropsWithChildren<{
    colors: Record<string, string>;
    saveFunction: (
        name: string,
        color: string | undefined,
        previous: string | undefined,
    ) => void;
    deleteFunction: (name: string) => void;
}>;

const ColorEditContext = createContext<ColorEditContextValue | undefined>(
    undefined,
);

export const ColorEditContextProvider = ({
    colors,
    saveFunction,
    deleteFunction,
    children,
}: ColorEditContextProviderProps) => {
    const [previous, setPrevious] = useState<string | undefined>(undefined);
    const [name, setName] = useState<string | undefined>(undefined);
    const [color, setColor] = useState<string | undefined>('');
    const [deleting, setDeleting] = useState(false);

    const onNameChange = useCallback((value: string) => {
        setName(value.toLowerCase().replace(/[^a-z0-9-]/g, '-'));
    }, []);

    const onColorChange = useCallback((value: string) => {
        setColor(value.toLowerCase());
    }, []);

    const editColor = useCallback((name: string, color: string) => {
        setName(name);
        setColor(color);
        setPrevious(name);
    }, []);

    const discardEdit = useCallback(() => {
        setName(undefined);
        setColor(undefined);
        setPrevious(undefined);
    }, []);

    const finishEdit = useCallback(() => {
        if (name === undefined) return;
        if (name.length) {
            saveFunction(name, color, previous);
        } else {
            saveFunction(
                'new-color-' + Math.floor(Math.random() * 1000),
                color,
                previous,
            );
        }
        discardEdit();
    }, [name, color, previous, saveFunction, discardEdit]);

    const deleteColor = useCallback(
        (name: string) => {
            deleteFunction(name);
        },
        [deleteFunction],
    );

    const editNewColor = useCallback(() => {
        setName('');
        setColor(hsvToHex(randomHSVColor(Math.floor(Math.random() * 100))));
    }, []);

    const sharedState = useMemo(() => {
        return {
            alreadyExists:
                name !== undefined && previous !== name && !!colors[name],
            open: name !== undefined,
            name,
            color,
            deleting,
            setDeleting,
            onNameChange,
            onColorChange,
            editColor,
            finishEdit,
            discardEdit,
            editNewColor,
            deleteColor,
        };
    }, [
        name,
        previous,
        color,
        deleting,
        onNameChange,
        onColorChange,
        editColor,
        finishEdit,
        discardEdit,
        editNewColor,
        deleteColor,
    ]);
    return (
        <ColorEditContext.Provider value={sharedState}>
            {children}
        </ColorEditContext.Provider>
    );
};

export const useColorEditContext = () => {
    const context = useContext(ColorEditContext);
    if (!context) {
        throw new Error(
            'useColorEditContext must be used within ColorEditContextProvider',
        );
    }
    return context;
};
