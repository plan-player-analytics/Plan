import React, { useState } from 'react';
import { Col, Row } from 'react-bootstrap';

type Slice = {
    header: React.ReactNode;
    body: React.ReactNode;
};

type Props = {
    slices: Slice[];
    open?: boolean;
    alignment?: React.CSSProperties['textAlign'];
};

type SliceBodyProps = {
    i: number;
    open: boolean;
    slice: Slice;
};

type SliceHeaderProps = SliceBodyProps & {
    onClick: () => void;
    alignment?: React.CSSProperties['textAlign'];
};

const SliceHeader = ({
    i,
    open,
    onClick,
    slice,
    alignment,
}: SliceHeaderProps) => (
    <li className='nav-item mb-1'>
        <button
            id={'slice_h_' + i}
            type='button'
            aria-controls={'slice_t_' + i}
            aria-expanded={open}
            className={
                'clickable btn w-100 ' +
                (open ? 'btn-action' : 'btn-outline-secondary')
            }
            data-bs-target={'#slice_t_' + i}
            data-bs-toggle='collapse'
            onClick={onClick}
            style={{ textAlign: alignment }}>
            {slice.header}
        </button>
    </li>
);

const SliceBody = ({ i, open, slice }: SliceBodyProps) => {
    return (
        <div
            className={'collapse' + (open ? ' open show' : 'closed')}
            data-bs-parent='#tableAccordion'
            id={'slice_t_' + i}
            style={open ? {} : { display: 'none' }}>
            {slice.body}
        </div>
    );
};

const SideNavTabs = ({ slices, open, alignment }: Props) => {
    const [openSlice, setOpenSlice] = useState(open ? 0 : -1);

    return (
        <Row>
            <Col md={2}>
                <ul className={'nav flex-column'}>
                    {slices.length ? (
                        slices.map((slice, i) => (
                            <SliceHeader
                                key={'slice-' + i}
                                i={i}
                                slice={slice}
                                open={openSlice === i}
                                onClick={() => setOpenSlice(i)}
                                alignment={alignment}
                            />
                        ))
                    ) : (
                        <li className={'nav-item'}>No Data</li>
                    )}
                </ul>
            </Col>
            <Col md={10}>
                {slices.length ? (
                    slices.map((slice, i) => (
                        <SliceBody
                            key={'slice-' + i}
                            i={i}
                            slice={slice}
                            open={openSlice === i}
                        />
                    ))
                ) : (
                    <p>No Data</p>
                )}
            </Col>
        </Row>
    );
};

export default SideNavTabs;
