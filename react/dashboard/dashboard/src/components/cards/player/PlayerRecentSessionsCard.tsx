import RecentSessionsCard from '../common/RecentSessionsCard';
import { useGenericFilter } from '../../../dataHooks/genericFilterContextHook';
import { useSessions } from '../../../dataHooks/sessionsHooks';
import { ErrorViewCard } from '../../../views/ErrorView';
import type { FinishedSession } from '../../../dataHooks/model/session/FinishedSession';

type Props = {
    player: {
        sessions?: FinishedSession[];
    };
};

const PlayerRecentSessionsCard = ({ player }: Props) => {
    const { after, before, player: playerUUID } = useGenericFilter();
    const { data: sessions, error: loadingError } = useSessions({
        after,
        before,
        player: playerUUID,
    });

    if (loadingError) {
        return <ErrorViewCard error={loadingError} />;
    }
    return (
        <RecentSessionsCard
            sessions={sessions || player.sessions}
            isPlayer={true}
            isNetwork={false}
        />
    );
};

export default PlayerRecentSessionsCard;
