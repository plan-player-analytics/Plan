import React, { ReactNode, useState } from 'react';
import ExtensionIcon from './ExtensionIcon';
import DataTablesTable from '../table/DataTablesTable';
import ColoredText from '../text/ColoredText';
import { Link } from 'react-router';
import FormattedTime from '../text/FormattedTime.js';
import FormattedDate from '../text/FormattedDate';
import {
    ExtensionTableCell,
    ExtensionTableData,
} from '../../dataHooks/model/extension/ExtensionData';
import { useTranslation } from 'react-i18next';
import styles from './ExtensionTable.module.scss';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';
import { faSearch } from '@fortawesome/free-solid-svg-icons';

type Props = {
    table: ExtensionTableData;
    onFirstColumnClick?: (value: string) => void;
    onSecondColumnClick?: (value: string) => void;
};

type ExtensionGroupNameCellProps = {
    tableName: string;
    rowIndex: number;
    groupName: string;
    onClick: () => void;
    children: ReactNode;
};

const ExtensionGroupNameCell = ({
    tableName,
    rowIndex,
    groupName,
    onClick,
    children,
}: ExtensionGroupNameCellProps) => (
    <button
        type='button'
        id={
            'extension-group-name-' +
            encodeURIComponent(tableName) +
            '-' +
            rowIndex +
            '-' +
            encodeURIComponent(groupName)
        }
        className='btn btn-link p-0 text-start'
        onClick={onClick}>
        {children}
    </button>
);

type ExtensionGroupQueryCellProps = {
    tableName: string;
    rowIndex: number;
    groupName: string;
    children: ReactNode;
    title: string;
    onClick: (groupName: string) => void;
};

const ExtensionGroupQueryCell = ({
    tableName,
    rowIndex,
    groupName,
    children,
    title,
    onClick,
}: ExtensionGroupQueryCellProps) => (
    <span
        className='d-inline-flex align-items-center'
        style={{
            justifyContent: 'space-between',
            width: '100%',
        }}>
        {children}
        <button
            type='button'
            id={
                'extension-group-query-' +
                encodeURIComponent(tableName) +
                '-' +
                rowIndex +
                '-' +
                encodeURIComponent(groupName)
            }
            className='btn btn-link p-0 ms-2'
            title={title}
            aria-label={title}
            onClick={(event) => {
                event.stopPropagation();
                onClick(groupName);
            }}>
            <FontAwesomeIcon icon={faSearch} />
        </button>
    </span>
);

const ExtensionDataTable = ({
    table,
    onFirstColumnClick,
    onSecondColumnClick,
}: Props) => {
    const { t } = useTranslation();

    const [id] = useState(
        'extension-table-' +
            Date.now() +
            '-' +
            Math.floor(Math.random() * 100000),
    );
    const mapToCell = (cell: ExtensionTableCell) => {
        const value = cell.value;
        switch (cell.format) {
            case 'BOOLEAN':
                return t(value ? 'plugin.generic.yes' : 'plugin.generic.no');
            case 'TIME_MILLISECONDS':
                return <FormattedTime timeMs={value} />;
            case 'DATE_YEAR':
                return <FormattedDate date={value} />;
            case 'DATE_SECOND':
                return <FormattedDate date={value} includeSeconds />;
            case 'PLAYER_NAME':
                return <Link to={'/player/' + value}>{value}</Link>;
            case 'NONE':
                return value;
            case 'CHAT_COLORED':
            default:
                return <ColoredText text={value || String(value)} />;
        }
    };

    const data = {
        columns: table.table.columns.map((column, i) => {
            return {
                title: (
                    <>
                        <ExtensionIcon icon={table.table.icons[i]} /> {column}
                    </>
                ),
                data: {
                    _: `col${i}Value`,
                    display: `col${i}Display`,
                },
            };
        }),
        data: table.table.rows.map((row, rowIndex) => {
            const dataRow: { [key: string]: string | ReactNode } = {};
            row.forEach((cell, j) => {
                dataRow[`col${j}Value`] = cell.value || cell;
                const display = mapToCell(cell);
                if (j === 0 && onFirstColumnClick) {
                    dataRow[`col${j}Display`] = (
                        <ExtensionGroupNameCell
                            tableName={table.tableName}
                            rowIndex={rowIndex}
                            groupName={String(cell.value ?? '')}
                            onClick={() =>
                                onFirstColumnClick(String(cell.value ?? ''))
                            }>
                            {display}
                        </ExtensionGroupNameCell>
                    );
                } else if (j === 1 && onSecondColumnClick) {
                    dataRow[`col${j}Display`] = (
                        <ExtensionGroupQueryCell
                            tableName={table.tableName}
                            rowIndex={rowIndex}
                            groupName={String(row[0]?.value ?? '')}
                            title={t('html.label.query')}
                            onClick={onSecondColumnClick}>
                            {display}
                        </ExtensionGroupQueryCell>
                    );
                } else {
                    dataRow[`col${j}Display`] = display;
                }
            });
            return dataRow;
        }),
    };
    const options = {
        responsive: true,
        deferRender: true,
        columns: data.columns,
        data: data.data,
        pagingType: 'numbers',
        order: [[1, 'desc']],
    };
    const rowKeyFunction = (row: any, column: any) => {
        const valueFields = Object.entries(row)
            .filter((e) => typeof e[0] === 'string' && e[0].includes('Value'))
            .map((e) => String(e[1]));
        return valueFields.join('-') + '-' + String(column?.data?._);
    };

    return (
        <DataTablesTable
            id={id}
            options={options}
            rowKeyFunction={rowKeyFunction}
            colorClass={table.tableColorClass}
            className={styles.extensionTable}
            expandComponent={undefined}
            clickableRows={undefined}
        />
    );
};

const ExtensionTable = ({
    table,
    onFirstColumnClick,
    onSecondColumnClick,
}: Props) => {
    return (
        <ExtensionDataTable
            table={table}
            onFirstColumnClick={onFirstColumnClick}
            onSecondColumnClick={onSecondColumnClick}
        />
    );
};

export default ExtensionTable;
