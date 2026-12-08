import {
    createContext,
    PropsWithChildren,
    useCallback,
    useContext,
    useMemo,
    useRef,
    useState,
} from 'react';
import Highcharts from 'highcharts/esm/highstock';

type GraphExtremesEvent = Highcharts.AxisSetExtremesEventObject;

type GraphExtremesContextValue = {
    extremes?: { min: number; max: number };
    onSetExtremes: (event: GraphExtremesEvent) => void;
};

const GraphExtremesContext = createContext<
    GraphExtremesContextValue | undefined
>(undefined);

export const GraphExtremesContextProvider = ({
    children,
}: PropsWithChildren) => {
    const currentDebounce = useRef<ReturnType<typeof setTimeout> | null>(null);

    const [min, setMin] = useState<number | undefined>(undefined);
    const [max, setMax] = useState<number | undefined>(undefined);

    const onSetExtremes = useCallback(
        (event: GraphExtremesEvent) => {
            if (currentDebounce.current) clearTimeout(currentDebounce.current);
            currentDebounce.current = setTimeout(() => {
                if (event?.trigger) {
                    setMin(event.min);
                    setMax(event.max);
                }
            }, 500);
        },
        [setMin, setMax],
    );

    const sharedState = useMemo(() => {
        if (min !== undefined && max !== undefined) {
            return { extremes: { min, max }, onSetExtremes };
        }
        return { onSetExtremes };
    }, [min, max]);

    return (
        <GraphExtremesContext.Provider value={sharedState}>
            {children}
        </GraphExtremesContext.Provider>
    );
};

export const useGraphExtremesContext = () => {
    const context = useContext(GraphExtremesContext);
    if (!context) {
        throw new Error(
            'useGraphExtremesContext must be used within GraphExtremesContextProvider',
        );
    }
    return context;
};
